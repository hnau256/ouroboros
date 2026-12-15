package org.hnau.bagent.processor.circle.async

import ai.koog.serialization.KSerializerTypeToken
import ai.koog.serialization.annotations.InternalKoogSerializationApi
import ai.koog.serialization.typeToken
import arrow.core.Either
import arrow.core.NonEmptyList
import arrow.core.raise.either
import arrow.core.toNonEmptyListOrNull
import kotlinx.serialization.json.Json
import org.hnau.bagent.db.Description
import org.hnau.bagent.db.ToolId
import org.hnau.bagent.db.async.AsyncLaunchInfo
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.processor.async.AsyncRegistry
import org.hnau.bagent.processor.async.AsyncToolInfo
import org.hnau.bagent.processor.changes.DeferredChanges
import org.hnau.bagent.processor.circle.tool.ToolInfo
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.foldBoolean

@OptIn(InternalKoogSerializationApi::class)
class CircleAsyncProcessor(
    asyncToolInfos: List<KeyValue<ToolId, AsyncToolInfo<*, *>>>,
    private val dependencies: Dependencies,
) : DeferredChanges {

    @Pipe
    interface Dependencies {

        val asyncRegistry: AsyncRegistry

        val strings: Strings
    }

    data class Strings(
        val prompt: (active: List<AsyncLaunchInfo>) -> MarkDown = { active ->
            val instruction = "Async tasks run after you finish and wake you up with a new memory event when they complete. " +
                    "The task description is a short, unique label used to recognize which task completed; " +
                    "put plans and instructions in memory, not in the task description. " +
                    "Active async tasks are already running; do not schedule them again."
            val tasks = active.isEmpty().foldBoolean(
                ifTrue = {
                    "No active async tasks."
                },
                ifFalse = {
                    "Active async tasks:\n" + active.joinToString("\n") { launchInfo ->
                        "- ${launchInfo.description.markDown.text} " +
                                "(tool: ${launchInfo.id.id}, arguments: ${launchInfo.serializedArgument})"
                    }
                },
            )
            MarkDown("$instruction\n$tasks")
        },
        val scheduled: (launches: NonEmptyList<AsyncLaunchInfo>) -> MarkDown = { launches ->
            MarkDown(
                "The following async tasks will be launched after the circle finishes:\n" +
                        launches.joinToString("\n") { launchInfo ->
                            "- ${launchInfo.description.markDown.text}"
                        }
            )
        },
        val toolNotFound: (id: ToolId) -> MarkDown = { id ->
            MarkDown("Tool \"${id.id}\" is not available, so the async task cannot be launched.")
        },
        val unableParseArgument: (id: ToolId, error: Throwable) -> MarkDown = { id, error ->
            MarkDown(
                "Arguments of tool \"${id.id}\" cannot be parsed, so the async task cannot be launched: " +
                        "${error.message}"
            )
        },
        val launchErrors: (errors: NonEmptyList<MarkDown>) -> MarkDown = { errors ->
            MarkDown(
                "Some async tasks could not be launched:\n" +
                        errors.joinToString("\n") { error ->
                            "- ${error.text}"
                        }
            )
        },
        val toolDescriptionSuffix: String = " Tool will return immediately. " +
                "Real execution will be launched after circle.",
        val scheduledResponse: String = "Tool scheduled after circle",
    )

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
        .let(dependencies.strings.prompt)

    private fun <I, O> AsyncToolInfo<I, O>.toAsyncScheduler(
        id: ToolId,
    ): ToolInfo<Described<I>, String> = ToolInfo(
        description = tool.description + dependencies.strings.toolDescriptionSuffix,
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
        dependencies.strings.scheduledResponse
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
            second = dependencies.strings.scheduled(nonEmptyNotReviewed),
        )
    }

    override suspend fun applyUpdates(): Either<MarkDown, Unit> = either {
        val nonEmptyLaunches = updateState { state -> state to state.reviewed }
            .toNonEmptyListOrNull()
            ?: return@either

        val strings = dependencies.strings

        dependencies
            .asyncRegistry
            .launch(nonEmptyLaunches)
            .mapLeft { errors ->
                raise(
                    strings.launchErrors(
                        errors.map { error ->
                            error.describe(strings = strings)
                        }
                    )
                )
            }
    }
}