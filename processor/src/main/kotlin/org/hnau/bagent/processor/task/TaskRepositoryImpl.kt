package org.hnau.bagent.processor.task

import arrow.core.NonEmptyList
import arrow.core.NonEmptySet
import arrow.core.nonEmptyListOf
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.hnau.bagent.processor.message.RequestRole
import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.bagent.processor.message.TaskMessage.ResponsePart
import org.hnau.bagent.processor.message.TaskMessage.ResponsePart.ToolRequestRecord
import org.hnau.bagent.processor.message.TaskMessage.ResponsePart.ToolRequestRecord.State
import org.hnau.bagent.processor.message.TextPart
import org.hnau.bagent.processor.message.fold
import org.hnau.bagent.processor.message.foldRaw
import org.hnau.bagent.processor.plugin.tool.ToolCall
import org.hnau.bagent.processor.plugin.tool.ToolResponse
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.foldNullable
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

internal class TaskRepositoryImpl(
    private val storage: TaskStorage,
    scope: CoroutineScope,
    initial: TaskRecord,
) : TaskRepository {

    private val record: MutableStateFlow<TaskRecord> = MutableStateFlow(initial)

    val state: StateFlow<TaskState> = record.mapState(scope) { taskRecord ->
        taskRecord.toTaskState()
    }


    private suspend fun addMessage(
        kind: TaskMessage.Kind,
    ) {

        val previous = record
            .value
            .lastMessage
            ?.timestamp
            ?: Instant.DISTANT_PAST

        addMessage(
            TaskMessage(
                timestamp = maxOf(
                    Clock.System.now(),
                    previous + 1.milliseconds,
                ),
                kind = kind,
            )
        )
    }

    private suspend fun addMessage(message: TaskMessage) {
        storage.appendMessage(message)
        record.update { it.copy(lastMessage = message) }
    }

    private suspend fun setArchived(isArchived: Boolean) {
        storage.setArchived(isArchived)
        record.update { it.copy(isArchived = isArchived) }
    }

    private suspend fun approveToolCalls(ids: NonEmptySet<ToolCall.Id>) {
        updateLastToolRequests { record ->
            record.state.fold(
                ifAwaitingDecision = {
                    (record.request.id in ids).foldBoolean(
                        ifTrue = { record.copy(state = State.AwaitingExecution) },
                        ifFalse = { record },
                    )
                },
                ifAwaitingExecution = { record },
                ifCompleted = { record },
            )
        }
    }

    private suspend fun denyToolCalls(idReasons: NonEmptySet<KeyValue<ToolCall.Id, String>>) {
        val reasons = idReasons.associate { it.key to it.value }
        updateLastToolRequests { record ->
            record.state.fold(
                ifAwaitingDecision = {
                    reasons[record.request.id].foldNullable(
                        ifNull = { record },
                        ifNotNull = { reason ->
                            record.copy(
                                state = State.Completed(
                                    ToolResponse(
                                        output = reason,
                                        isError = true,
                                    ),
                                ),
                            )
                        },
                    )
                },
                ifAwaitingExecution = { record },
                ifCompleted = { record },
            )
        }
    }

    private suspend fun addToolsResults(results: NonEmptyList<KeyValue<ToolCall.Id, ToolResponse>>) {
        val resultsById = results.associate { it.key to it.value }
        updateLastToolRequests { record ->
            val result = resultsById[record.request.id] ?: return@updateLastToolRequests record
            record.state.fold(
                ifAwaitingDecision = { record },
                ifAwaitingExecution = { record.copy(state = State.Completed(result)) },
                ifCompleted = { record },
            )
        }
    }

    private suspend fun updateLastToolRequests(
        transform: (ToolRequestRecord) -> ToolRequestRecord,
    ) {
        val current = record.value.lastMessage ?: return
        val parts = current.kind.fold(
            ifRequest = { _, _ -> null },
            ifAssistant = { it },
        ) ?: return
        val updated = current.copy(
            kind = TaskMessage.Kind.Assistant(
                parts = parts.map { part ->
                    part.foldRaw(
                        ifText = { it },
                        ifToolRequestRecord = { transform(it) },
                    )
                }
            )
        )
        storage.updateMessage(updated)
        record.update { it.copy(lastMessage = updated) }
    }

    private fun TaskRecord.toTaskState(): TaskState {
        val archive: suspend () -> Unit = { setArchived(true) }
        val unarchive: suspend () -> Unit = { setArchived(false) }

        if (isArchived) {
            return TaskState.Archived(unarchive = unarchive)
        }

        val message = lastMessage
            ?: return waitingForUserAnswer(archive)

        return message.kind.fold(
            ifRequest = { _, _ -> waitingForLLM() },
            ifAssistant = { parts ->

                val requests = parts
                    .filterIsInstance<ToolRequestRecord>()
                    .toNonEmptyListOrNull()
                    ?: return@fold waitingForUserAnswer(archive)

                requests
                    .mapNotNull { record ->
                        record.state.fold(
                            ifAwaitingDecision = {
                                KeyValue(
                                    record.request.id,
                                    record.request.call
                                )
                            },
                            ifAwaitingExecution = { null },
                            ifCompleted = { null },
                        )
                    }
                    .toNonEmptyListOrNull()
                    ?.let { awaitingDecision ->
                        return@fold TaskState.WaitingForUser(
                            archive = archive,
                            reason = TaskState.WaitingForUser.Reason.ToolCallApproving(
                                toolsToApprove = awaitingDecision,
                                approveToolCalls = ::approveToolCalls,
                                denyToolCalls = ::denyToolCalls,
                            ),
                        )
                    }


                requests
                    .mapNotNull { record ->
                        record.state.fold(
                            ifAwaitingDecision = { null },
                            ifAwaitingExecution = {
                                KeyValue(
                                    record.request.id,
                                    record.request.call
                                )
                            },
                            ifCompleted = { null },
                        )
                    }
                    .toNonEmptyListOrNull()
                    ?.let { awaitingExecution ->
                        return@fold TaskState.WaitingForTools(
                            toolsToExecute = awaitingExecution,
                            addToolsResults = ::addToolsResults,
                        )
                    }

                waitingForLLM()
            },
        )
    }

    private fun waitingForUserAnswer(
        archive: suspend () -> Unit,
    ): TaskState = TaskState.WaitingForUser(
        archive = archive,
        reason = TaskState.WaitingForUser.Reason.Answer(
            addUserAnswer = { message ->
                addMessage(
                    kind = TaskMessage.Kind.Request(
                        parts = nonEmptyListOf(TextPart(message)),
                        role = RequestRole.User,
                    ),
                )
            },
        ),
    )

    private fun waitingForLLM(): TaskState = TaskState.WaitingForLLM(
        addLLMAnswer = { parts ->
            addMessage(
                kind = TaskMessage.Kind.Assistant(
                    parts = parts.map { answerPart ->
                        answerPart.fold(
                            ifText = ResponsePart::Text,
                            ifToolCallPart = ToolRequestRecord::createInitial,
                        )
                    },
                ),
            )
        },
    )
}
