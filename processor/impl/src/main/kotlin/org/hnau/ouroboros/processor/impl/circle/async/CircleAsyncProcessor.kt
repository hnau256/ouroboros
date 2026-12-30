package org.hnau.ouroboros.processor.impl.circle.async

import ai.koog.serialization.typeToken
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
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKeyAllocator
import org.hnau.ouroboros.processor.impl.async.AsyncLaunchPreparer
import org.hnau.ouroboros.processor.impl.async.AsyncRegistry
import org.hnau.ouroboros.processor.impl.async.AsyncToolInfo
import org.hnau.ouroboros.processor.impl.async.PreparedAsyncLaunch
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo

internal class CircleAsyncProcessor internal constructor(
    private val asyncToolInfos: List<KeyValue<ToolId, AsyncToolInfo<*, *>>>,
    private val asciiKeyAllocator: AsciiKeyAllocator,
    private val dependencies: Dependencies,
) {

    @Pipe
    internal interface Dependencies {

        val asyncRegistry: AsyncRegistry
    }

    private data class State(
        val launches: Map<AsyncLaunchId, PreparedAsyncLaunch>,
        val cancellations: Map<AsyncLaunchId, AsyncInfo>,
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

    private val activeAsyncTasks: Map<AsyncLaunchId, AsyncInfo> =
        dependencies
            .asyncRegistry
            .active
            .value

    private inline fun <R> updateState(
        update: (State) -> Pair<State, R>,
    ): R = synchronized(stateLock) {
        (val newState = first, val result = second) = update(state)
        state = newState
        result
    }

    internal val tools: List<KeyValue<ToolId, ToolInfo<*, *>>> =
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

    internal val stateDescription: MarkDown = activeAsyncTasks
        .entries
        .toNonEmptyListOrNull()
        .foldNullable(
            ifNull = { MarkDown("No active async tasks.") },
            ifNotNull = { active ->
                MarkDown(
                    active.joinToString(separator = "\n") { (val id = key, val async = value) ->
                        "- ${id.key.code} " +
                                "(tool: ${async.toolId.id}, arguments: ${async.arguments.text})"
                    }
                )
            },
        )

    private fun scheduleCancellation(
        id: AsyncLaunchId,
    ) {
        val async = activeAsyncTasks[id]
            ?: error("Active async task ${id.key.code} is not found.")
        updateState { current ->
            current.copy(
                cancellations = current.cancellations + (id to async),
            ) to Unit
        }
    }

    private fun <I, O> AsyncToolInfo<I, O>.toAsyncScheduler(
        toolId: ToolId,
    ): ToolInfo<I, AsyncLaunchId> = ToolInfo(
        description = tool.description + " Tool will return immediately. " +
                "Real execution will be launched after circle. " +
                "Returns the task key; store it in memory together with the reason for scheduling.",
        inType = tool.inType,
        outType = typeToken<AsyncLaunchId>(),
        argumentDescriptions = tool.argumentDescriptions,
    ) { argument ->
        val launchId = AsyncLaunchId(
            key = asciiKeyAllocator.next(),
        )
        val launchInfo = AsyncLaunchInfo(
            toolId = toolId,
            serializedArgument = Json.encodeToJsonElement(
                serializer = argumentSerializer,
                value = argument,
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
        launchId
    }

    internal fun describeUpdates(): MarkDown? {
        val current = updateState { current -> current to current }
        return buildList {
            current.launches
                .entries
                .toNonEmptyListOrNull()
                ?.let { launches ->
                    add(
                        "The following async tasks will be launched after the circle finishes:\n" +
                                launches.joinToString("\n") { (val id = key, val launch = value) ->
                                    "- ${id.key.code} ${launch.launchInfo.toolId.id}: " +
                                            launch.argumentDescription.text
                                }
                    )
                }
            current.cancellations
                .entries
                .toNonEmptyListOrNull()
                ?.let { cancellations ->
                    add(
                        "The following async tasks will be canceled after the circle finishes:\n" +
                                cancellations.joinToString("\n") { (val id = key, val async = value) ->
                                    "- ${id.key.code} ${async.toolId.id}: ${async.arguments.text}"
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
        current.cancellations.values.forEach { async ->
            async.cancel()
        }
    }
}
