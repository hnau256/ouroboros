package org.hnau.bagent.processor.circle.async

import ai.koog.serialization.typeToken
import arrow.core.Either
import arrow.core.raise.either
import arrow.core.toNonEmptyListOrNull
import kotlinx.serialization.json.Json
import org.hnau.bagent.db.Described
import org.hnau.bagent.db.ToolId
import org.hnau.bagent.db.async.AsyncLaunchInfo
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.processor.async.AsyncRegistry
import org.hnau.bagent.processor.async.AsyncToolInfo
import org.hnau.bagent.processor.changes.DeferredChanges
import org.hnau.bagent.processor.circle.tool.ToolInfo
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue

class CircleAsyncProcessor(
    asyncToolInfos: List<KeyValue<ToolId, AsyncToolInfo<*, *>>>,
    private val dependencies: Dependencies,
) : DeferredChanges {

    @Pipe
    interface Dependencies {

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

    val tools: List<KeyValue<ToolId, ToolInfo<*, String>>> = asyncToolInfos.map { idWithTool ->
        idWithTool.map { tool ->
            tool.toAsyncScheduler(
                id = idWithTool.key,
            )
        }

    }

    val prompt: MarkDown = dependencies
        .asyncRegistry
        .active
        .value
        .let { activeAsyncs ->
            TODO("Description from $activeAsyncs")
        }

    private fun <I, O> AsyncToolInfo<I, O>.toAsyncScheduler(
        id: ToolId,
    ): ToolInfo<Described<I>, String> = ToolInfo(
        description = tool.description + "\n\n Tool will return immediately. Real execution will be launched after circle",
        inType = tool.inType,
        outType = typeToken<String>(),
    ) { describedArgument ->
        updateState { current ->
            current.copy(
                notReviewed = state.notReviewed + AsyncLaunchInfo(
                    id = id,
                    serializedArgument = Json.encodeToJsonElement(
                        serializer = argumentSerializer,
                        value = describedArgument.value,
                    ),
                    description = describedArgument.description,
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
            second = TODO("description from $nonEmptyNotReviewed"),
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
                    TODO("Describe $errors")
                )
            }
    }
}