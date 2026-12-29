package org.hnau.ouroboros.processor.impl.circle.async

import ai.koog.serialization.KSerializerTypeToken
import ai.koog.serialization.annotations.InternalKoogSerializationApi
import ai.koog.serialization.typeToken
import arrow.core.Either
import arrow.core.raise.either
import arrow.core.toNonEmptyListOrNull
import kotlinx.serialization.json.Json
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.processor.api.async.AsyncLaunchId
import org.hnau.ouroboros.processor.api.async.AsyncLaunchInfo
import org.hnau.ouroboros.processor.api.async.Description
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKeyAllocator
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKeyStorage
import org.hnau.ouroboros.processor.impl.async.AsyncRegistry
import org.hnau.ouroboros.processor.impl.async.AsyncToolInfo
import org.hnau.ouroboros.processor.impl.changes.DeferredChanges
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
        val reviewed: Map<AsyncLaunchId, AsyncLaunchInfo>,
        val notReviewed: Map<AsyncLaunchId, AsyncLaunchInfo>,
    ) {

        companion object {

            val empty = State(
                reviewed = emptyMap(),
                notReviewed = emptyMap(),
            )
        }
    }

    private val stateLock = Any()

    private var state: State = State.empty

    private val activeAsyncKeys: AsciiKeyStorage<AsyncLaunchId> = AsciiKeyStorage(
        allocator = asciiKeyAllocator,
    )

    private inline fun <R> updateState(
        update: (State) -> Pair<State, R>,
    ): R = synchronized(stateLock) {
        (val newState = first, val result = second) = update(state)
        state = newState
        result
    }

    internal val tools: List<KeyValue<ToolId, ToolInfo<*, String>>> = asyncToolInfos.map { idWithTool ->
        idWithTool.map { tool ->
            tool.toAsyncScheduler(
                toolId = idWithTool.key,
            )
        }

    }

    internal val stateDescription: MarkDown = dependencies
        .asyncRegistry
        .active
        .value
        .entries
        .toNonEmptyListOrNull()
        .foldNullable(
            ifNull = { MarkDown("No active async tasks.") },
            ifNotNull = { active ->
                MarkDown(
                    active.joinToString(separator = "\n") { entry ->
                        val id = entry.key
                        val async = entry.value
                        val asciiKey = activeAsyncKeys.put(id)
                        "- ${asciiKey.code} ${async.description.text} " +
                                "(tool: ${async.toolId.id}, arguments: ${async.arguments.text})"
                    }
                )
            },
        )

    private fun <I, O> AsyncToolInfo<I, O>.toAsyncScheduler(
        toolId: ToolId,
    ): ToolInfo<Described<I>, String> = ToolInfo(
        description = tool.description + " Tool will return immediately. " +
                "Real execution will be launched after circle.",
        inType = KSerializerTypeToken(Described.serializer(argumentSerializer)),
        outType = typeToken<String>(),
    ) { argument ->
        updateState { current ->
            current.copy(
                notReviewed = current.notReviewed + (
                        AsyncLaunchId.new() to AsyncLaunchInfo(
                            toolId = toolId,
                            serializedArgument = Json.encodeToJsonElement(
                                serializer = argumentSerializer,
                                value = argument.value,
                            ),
                            description = Description(
                                MarkDown(argument.description),
                            ),
                        )
                        )
            ) to Unit
        }
        "Tool scheduled after circle"
    }

    override fun getNotReviewedUpdatesAndMarkThemAsReviewed(): MarkDown? = updateState { current ->
        val notReviewed = current.notReviewed
        if (notReviewed.isEmpty()) {
            return@updateState current to null
        }
        Pair(
            first = State(
                reviewed = current.reviewed + notReviewed,
                notReviewed = emptyMap(),
            ),
            second = MarkDown(
                "The following async tasks will be launched after the circle finishes:\n" +
                        notReviewed.values.joinToString("\n") { launchInfo ->
                            "- ${launchInfo.description.markDown.text}"
                        }
            ),
        )
    }

    override suspend fun applyUpdates(): Either<MarkDown, Unit> = either {
        val launches = updateState { state -> state to state.reviewed }
        if (launches.isEmpty()) {
            return@either
        }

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
}
