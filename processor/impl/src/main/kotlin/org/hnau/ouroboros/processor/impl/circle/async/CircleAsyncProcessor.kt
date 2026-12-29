package org.hnau.ouroboros.processor.impl.circle.async

import ai.koog.serialization.KSerializerTypeToken
import ai.koog.serialization.annotations.InternalKoogSerializationApi
import ai.koog.serialization.typeToken
import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.raise.either
import arrow.core.toNonEmptyListOrNull
import kotlinx.serialization.json.Json
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.api.async.AsyncInfo
import org.hnau.ouroboros.processor.api.async.AsyncLaunchId
import org.hnau.ouroboros.processor.api.async.AsyncLaunchInfo
import org.hnau.ouroboros.processor.api.async.Description
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKey
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKeyAllocator
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKeyStorage
import org.hnau.ouroboros.processor.impl.async.AsyncRegistry
import org.hnau.ouroboros.processor.impl.async.AsyncToolInfo
import org.hnau.ouroboros.processor.impl.changes.DeferredChanges
import org.hnau.ouroboros.processor.impl.changes.ReviewedAndNot
import org.hnau.ouroboros.processor.impl.changes.addNotReviewed
import org.hnau.ouroboros.processor.impl.changes.emptyReviewedAndNot
import org.hnau.ouroboros.processor.impl.changes.markReviewed
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo

@OptIn(InternalKoogSerializationApi::class)
internal class CircleAsyncProcessor internal constructor(
    private val asyncToolInfos: List<KeyValue<ToolId, AsyncToolInfo<*, *>>>,
    asciiKeyAllocator: AsciiKeyAllocator,
    private val dependencies: Dependencies,
) : DeferredChanges {

    @Pipe
    internal interface Dependencies {

        val asyncRegistry: AsyncRegistry
    }

    private data class State(
        val launches: ReviewedAndNot<Map<AsyncLaunchId, AsyncLaunchInfo>>,
        val cancellations: ReviewedAndNot<Map<AsyncLaunchId, AsciiKey>>,
    ) {

        companion object {

            val empty = State(
                launches = emptyReviewedAndNot(),
                cancellations = emptyReviewedAndNot(),
            )
        }
    }

    private val stateLock = Any()

    private var state: State = State.empty

    private val activeAsyncKeys: AsciiKeyStorage<AsyncLaunchId> = AsciiKeyStorage(
        allocator = asciiKeyAllocator,
    )

    private val activeAsyncDescriptions: Map<AsyncLaunchId, KeyValue<AsciiKey, AsyncInfo>> =
        dependencies
            .asyncRegistry
            .active
            .value
            .entries
            .associate { entry ->
                val id = entry.key
                val async = entry.value
                id to KeyValue(
                    key = activeAsyncKeys.put(id),
                    value = async,
                )
            }

    private inline fun <R> updateState(
        update: (State) -> Pair<State, R>,
    ): R = synchronized(stateLock) {
        (val newState = first, val result = second) = update(state)
        state = newState
        result
    }

    internal val tools: List<KeyValue<ToolId, ToolInfo<*, String>>> =
        asyncToolInfos.map { idWithTool ->
            idWithTool.map { tool ->
                tool.toAsyncScheduler(
                    toolId = idWithTool.key,
                )
            }
        } + listOf(
            KeyValue(
                key = CancelAsyncTool.id,
                value = CancelAsyncTool.create(
                    cancel = ::scheduleCancellation,
                ),
            ),
        )

    internal val stateDescription: MarkDown = activeAsyncDescriptions
        .values
        .toNonEmptyListOrNull()
        .foldNullable(
            ifNull = { MarkDown("No active async tasks.") },
            ifNotNull = { active ->
                MarkDown(
                    active.joinToString(separator = "\n") { (val key = key, val async = value) ->
                        "- ${key.code} ${async.description.text} " +
                                "(tool: ${async.toolId.id}, arguments: ${async.arguments.text})"
                    }
                )
            },
        )

    private fun ensureActiveAsyncId(
        key: AsciiKey,
    ): AsyncLaunchId = activeAsyncKeys
        .get(key)
        .getOrElse {
            error("Active async task ${key.code} is not found.")
        }

    private fun scheduleCancellation(
        key: AsciiKey,
    ) {
        val asyncId = ensureActiveAsyncId(key)
        updateState { current ->
            current.copy(
                cancellations = current
                    .cancellations
                    .addNotReviewed(
                        key = asyncId,
                        value = key,
                    ),
            ) to Unit
        }
    }

    private fun <I, O> AsyncToolInfo<I, O>.toAsyncScheduler(
        toolId: ToolId,
    ): ToolInfo<Described<I>, String> = ToolInfo(
        description = tool.description + " Tool will return immediately. " +
                "Real execution will be launched after circle.",
        inType = KSerializerTypeToken(Described.serializer(argumentSerializer)),
        outType = typeToken<String>(),
    ) { argument ->
        val launchId = AsyncLaunchId.new()
        val launchInfo = AsyncLaunchInfo(
            toolId = toolId,
            serializedArgument = Json.encodeToJsonElement(
                serializer = argumentSerializer,
                value = argument.value,
            ),
            description = Description(
                MarkDown(argument.description),
            ),
        )
        updateState { current ->
            current.copy(
                launches = current
                    .launches
                    .addNotReviewed(
                        key = launchId,
                        value = launchInfo,
                    ),
            ) to Unit
        }
        "Tool scheduled after circle"
    }

    override fun getNotReviewedUpdatesAndMarkThemAsReviewed(): MarkDown? = updateState { current ->
        val notReviewedLaunches = current.launches.notReviewed
        val notReviewedCancellations = current.cancellations.notReviewed
        if (notReviewedLaunches.isEmpty() && notReviewedCancellations.isEmpty()) {
            return@updateState current to null
        }
        val changes = buildList {
            if (notReviewedLaunches.isNotEmpty()) {
                add(
                    "The following async tasks will be launched after the circle finishes:\n" +
                            notReviewedLaunches.values.joinToString("\n") { launchInfo ->
                                "- ${launchInfo.description.markDown.text}"
                            }
                )
            }
            if (notReviewedCancellations.isNotEmpty()) {
                add(
                    "The following async tasks will be canceled after the circle finishes:\n" +
                            notReviewedCancellations.entries.joinToString("\n") { entry ->
                                val id = entry.key
                                val key = entry.value
                                activeAsyncDescriptions[id]
                                    ?.value
                                    ?.description
                                    ?.text
                                    .foldNullable(
                                        ifNull = { "- ${key.code}" },
                                        ifNotNull = { description -> "- ${key.code} $description" },
                                    )
                            }
                )
            }
        }
        Pair(
            first = State(
                launches = current.launches.markReviewed(),
                cancellations = current.cancellations.markReviewed(),
            ),
            second = MarkDown(
                changes.joinToString(separator = "\n\n"),
            ),
        )
    }

    override suspend fun applyUpdates(): Either<MarkDown, Unit> = either {
        val reviewedState = updateState { current -> current to current }
        val launches = reviewedState.launches.reviewed
        val cancellations = reviewedState.cancellations.reviewed.keys
        if (launches.isNotEmpty()) {
            dependencies
                .asyncRegistry
                .launch(launches)
                .mapLeft { errors ->
                    raise(
                        MarkDown(
                            "Some async tasks could not be launched:\n" +
                                    errors.joinToString("\n") { error ->
                                        "- ${error.describe().text}"
                                    }
                        )
                    )
                }
        }
        cancellations.forEach { id ->
            activeAsyncDescriptions
                .get(id)
                ?.value
                ?.cancel
                ?.invoke()
        }
    }
}