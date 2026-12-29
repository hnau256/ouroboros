package org.hnau.ouroboros.processor.impl.circle.async

import ai.koog.serialization.KSerializerTypeToken
import ai.koog.serialization.annotations.InternalKoogSerializationApi
import ai.koog.serialization.typeToken
import arrow.core.getOrElse
import arrow.core.toNonEmptyListOrNull
import kotlinx.serialization.json.Json
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.foldNullable
import org.hnau.commons.kotlin.it
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.api.async.AsyncInfo
import org.hnau.ouroboros.processor.api.async.AsyncLaunchId
import org.hnau.ouroboros.processor.api.async.AsyncLaunchInfo
import org.hnau.ouroboros.processor.api.async.Description
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKey
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKeyAllocator
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKeyStorage
import org.hnau.ouroboros.processor.impl.async.AsyncLaunchPreparer
import org.hnau.ouroboros.processor.impl.async.AsyncRegistry
import org.hnau.ouroboros.processor.impl.async.AsyncToolInfo
import org.hnau.ouroboros.processor.impl.async.PreparedAsyncLaunch
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo

@OptIn(InternalKoogSerializationApi::class)
internal class CircleAsyncProcessor internal constructor(
    private val asyncToolInfos: List<KeyValue<ToolId, AsyncToolInfo<*, *>>>,
    asciiKeyAllocator: AsciiKeyAllocator,
    private val dependencies: Dependencies,
) {

    @Pipe
    internal interface Dependencies {

        val asyncRegistry: AsyncRegistry
    }

    private data class State(
        val launches: Map<AsyncLaunchId, PreparedAsyncLaunch>,
        val cancellations: Map<AsyncLaunchId, AsciiKey>,
    ) {

        companion object {

            val empty = State(
                launches = emptyMap(),
                cancellations = emptyMap(),
            )
        }
    }

    private val launchPreparer = AsyncLaunchPreparer(
        asyncToolInfos = asyncToolInfos,
    )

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
                cancellations = current.cancellations + (asyncId to key),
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
        val preparedLaunch = launchPreparer
            .prepare(
                launchInfo = launchInfo,
            )
            .fold(
                ifLeft = { launchError -> error(launchError.describe().text) },
                ifRight = ::it,
            )
        updateState { current ->
            current.copy(
                launches = current.launches + (launchId to preparedLaunch),
            ) to Unit
        }
        "Tool scheduled after circle"
    }

    internal fun describeUpdates(): MarkDown? {
        val current = updateState { current -> current to current }
        return buildList {
            current.launches
                .values
                .toNonEmptyListOrNull()
                ?.let { launches ->
                    add(
                        "The following async tasks will be launched after the circle finishes:\n" +
                                launches.joinToString("\n") { launch ->
                                    "- ${launch.launchInfo.description.markDown.text}"
                                }
                    )
                }
            current.cancellations
                .entries
                .toNonEmptyListOrNull()
                ?.let { cancellations ->
                    add(
                        "The following async tasks will be canceled after the circle finishes:\n" +
                                cancellations.joinToString("\n") { entry ->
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
            .toNonEmptyListOrNull()
            ?.joinToString(separator = "\n\n")
            ?.let(::MarkDown)
    }

    internal suspend fun applyUpdates() {
        val current = updateState { current -> current to current }
        dependencies
            .asyncRegistry
            .launch(
                launches = current.launches,
            )
        current.cancellations.forEach { entry ->
            val id = entry.key
            activeAsyncDescriptions
                .get(id)
                ?.value
                ?.cancel
                ?.invoke()
        }
    }
}
