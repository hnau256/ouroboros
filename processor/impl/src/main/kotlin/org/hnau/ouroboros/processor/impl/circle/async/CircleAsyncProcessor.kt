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
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.ouroboros.processor.api.async.Description
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.api.async.AsyncLaunchInfo
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.impl.async.AsyncRegistry
import org.hnau.ouroboros.processor.impl.async.AsyncToolInfo
import org.hnau.ouroboros.processor.impl.async.describeArgument
import org.hnau.ouroboros.processor.impl.changes.DeferredChanges
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo

@OptIn(InternalKoogSerializationApi::class)
internal class CircleAsyncProcessor internal constructor(
    private val asyncToolInfos: List<KeyValue<ToolId, AsyncToolInfo<*, *>>>,
    private val dependencies: Dependencies,
) : DeferredChanges {

    @Pipe
    internal interface Dependencies {

        val asyncRegistry: AsyncRegistry
    }

    private data class State(
        val reviewed: List<AsyncLaunchInfo>,
        val notReviewed: List<AsyncLaunchInfo>,
    ) {

        companion object {

            val empty = State(
                reviewed = emptyList(),
                notReviewed = emptyList(),
            )
        }
    }

    private val stateLock = Any()

    private var state: State = State.empty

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
                id = idWithTool.key,
            )
        }

    }

    internal val stateDescription: MarkDown = dependencies
        .asyncRegistry
        .active
        .value
        .let { active ->
            active.isEmpty().foldBoolean(
                ifTrue = {
                    MarkDown("No active async tasks.")
                },
                ifFalse = {
                    MarkDown(
                        active.joinToString("\n") { launchInfo ->
                            "- ${launchInfo.description.markDown.text} " +
                                    "(tool: ${launchInfo.id.id}, arguments: ${launchInfo.describeArgument().text})"
                        }
                    )
                },
            )
        }

    private fun AsyncLaunchInfo.describeArgument(): MarkDown {
        val asyncToolInfo = asyncToolInfos
            .firstOrNull { (val key) -> key == id }
            ?.value
            ?: return MarkDown("${serializedArgument} (tool \"${id.id}\" is not available)")
        return asyncToolInfo
            .describeArgument(serializedArgument)
            .fold(
                ifLeft = { error ->
                    MarkDown("${serializedArgument} (arguments cannot be described: ${error.message})")
                },
                ifRight = { argumentDescription -> argumentDescription },
            )
    }

    private fun <I, O> AsyncToolInfo<I, O>.toAsyncScheduler(
        id: ToolId,
    ): ToolInfo<Described<I>, String> = ToolInfo(
        description = tool.description + " Tool will return immediately. " +
                "Real execution will be launched after circle.",
        inType = KSerializerTypeToken(Described.serializer(argumentSerializer)),
        outType = typeToken<String>(),
    ) { argument ->
        updateState { current ->
            current.copy(
                notReviewed = current.notReviewed + AsyncLaunchInfo(
                    id = id,
                    serializedArgument = Json.encodeToJsonElement(
                        serializer = argumentSerializer,
                        value = argument.value,
                    ),
                    description = Description(
                        MarkDown(argument.description),
                    ),
                )
            ) to Unit
        }
        "Tool scheduled after circle"
    }

    override fun getNotReviewedUpdatesAndMarkThemAsReviewed(): MarkDown? = updateState { current ->
        val nonEmptyNotReviewed = current
            .notReviewed
            .toNonEmptyListOrNull()
            ?: return@updateState Pair(
                first = current,
                second = null,
            )
        Pair(
            first = State(
                reviewed = current.reviewed + nonEmptyNotReviewed,
                notReviewed = emptyList(),
            ),
            second = MarkDown(
                "The following async tasks will be launched after the circle finishes:\n" +
                        nonEmptyNotReviewed.joinToString("\n") { launchInfo ->
                            "- ${launchInfo.description.markDown.text}"
                        }
            ),
        )
    }

    override suspend fun applyUpdates(): Either<MarkDown, Unit> = either {
        val nonEmptyLaunches = updateState { state -> state to state.reviewed }
            .toNonEmptyListOrNull()
            ?: return@either

        dependencies
            .asyncRegistry
            .launch(nonEmptyLaunches)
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
