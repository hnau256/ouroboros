package org.hnau.bagent.processor.db

import arrow.core.NonEmptyList
import arrow.core.NonEmptySet
import arrow.core.nonEmptyListOf
import arrow.core.toNonEmptyListOrThrow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.hnau.bagent.processor.TaskRepository
import org.hnau.bagent.processor.TaskState
import org.hnau.bagent.processor.UserWaitingReason
import org.hnau.bagent.processor.dto.TaskId
import org.hnau.bagent.processor.dto.TaskMessage
import org.hnau.bagent.processor.dto.TaskMessage.ResponsePart.ToolRequest
import org.hnau.bagent.processor.dto.TaskMessage.SafeToolRequestState
import org.hnau.bagent.processor.dto.TaskMessage.UnsafeToolRequestState
import org.hnau.bagent.processor.dto.TextPart
import org.hnau.bagent.processor.dto.fold
import org.hnau.bagent.processor.dto.foldRaw
import org.hnau.bagent.processor.dto.plugin.tool.ToolCall
import org.hnau.bagent.processor.dto.plugin.tool.ToolResponse
import org.hnau.bagent.processor.dto.plugin.tool.ToolSafeness
import org.hnau.bagent.processor.dto.plugin.tool.fold
import org.hnau.bagent.processor.db.utils.DBAccessor
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.derivedStateFlowOf
import kotlin.time.Instant

internal data class TaskRecord(
    val id: TaskId,
    val isArchived: Boolean,
    val lastMessage: TaskMessage?,
)

internal class DBTaskRepository(
    val id: TaskId,
    private val db: DBAccessor,
    scope: CoroutineScope,
    initial: TaskRecord,
) : TaskRepository {

    private val record = MutableStateFlow(initial)

    val state: StateFlow<TaskState> = derivedStateFlowOf(scope) {
        record.state.toTaskState()
    }

    private suspend fun addUserMessage(parts: NonEmptyList<TextPart>) {
        addMessage(
            TaskMessage(
                timestamp = nextTimestamp(),
                kind = TaskMessage.Kind.User(parts = parts),
            )
        )
    }

    private suspend fun addAssistantMessage(parts: NonEmptyList<TaskMessage.ResponsePart>) {
        addMessage(
            TaskMessage(
                timestamp = nextTimestamp(),
                kind = TaskMessage.Kind.Assistant(parts = parts),
            )
        )
    }

    private suspend fun addMessage(message: TaskMessage) {
        db.appendMessage(
            taskId = id,
            message = message,
        )
        record.update { it.copy(lastMessage = message) }
    }

    private suspend fun setArchived(isArchived: Boolean) {
        db.setTaskArchived(
            taskId = id,
            isArchived = isArchived,
        )
        record.update { it.copy(isArchived = isArchived) }
    }

    private fun nextTimestamp(): Instant {
        val previous = record
            .value
            .lastMessage
            ?.timestamp
            ?.toEpochMilliseconds()
            ?: 0L
        return Instant.fromEpochMilliseconds(
            maxOf(System.currentTimeMillis(), previous + 1L),
        )
    }

    private suspend fun approveToolCalls(ids: NonEmptySet<ToolCall.Id>) {
        updateLastToolRequests { request ->
            request.kind.foldRaw(
                ifSafe = { request },
                ifUnsafe = { kind ->
                    kind.state.fold(
                        ifAwaitingDecision = {
                            if (request.id in ids) {
                                request.copy(
                                    kind = kind.copy(state = UnsafeToolRequestState.AwaitingExecution),
                                )
                            } else {
                                request
                            }
                        },
                        ifAwaitingExecution = { request },
                        ifDenied = { request },
                        ifExecuted = { request },
                    )
                },
            )
        }
    }

    private suspend fun denyToolCalls(idReasons: NonEmptySet<KeyValue<ToolCall.Id, String>>) {
        val reasons = idReasons.associate { it.key to it.value }
        updateLastToolRequests { request ->
            request.kind.foldRaw(
                ifSafe = { request },
                ifUnsafe = { kind ->
                    kind.state.fold(
                        ifAwaitingDecision = {
                            val reason = reasons[request.id]
                            if (reason != null) {
                                request.copy(
                                    kind = kind.copy(state = UnsafeToolRequestState.Denied(reason)),
                                )
                            } else {
                                request
                            }
                        },
                        ifAwaitingExecution = { request },
                        ifDenied = { request },
                        ifExecuted = { request },
                    )
                },
            )
        }
    }

    private suspend fun addToolsResults(results: NonEmptyList<KeyValue<ToolCall.Id, ToolResponse>>) {
        val resultsById = results.associate { it.key to it.value }
        updateLastToolRequests { request ->
            val result = resultsById[request.id] ?: return@updateLastToolRequests request
            request.kind.foldRaw(
                ifSafe = { kind ->
                    kind.state.fold(
                        ifAwaitingExecution = {
                            request.copy(
                                kind = kind.copy(state = SafeToolRequestState.Executed(result)),
                            )
                        },
                        ifExecuted = { request },
                    )
                },
                ifUnsafe = { kind ->
                    kind.state.fold(
                        ifAwaitingDecision = { request },
                        ifAwaitingExecution = {
                            request.copy(
                                kind = kind.copy(state = UnsafeToolRequestState.Executed(result)),
                            )
                        },
                        ifDenied = { request },
                        ifExecuted = { request },
                    )
                },
            )
        }
    }

    private suspend fun updateLastToolRequests(
        transform: (ToolRequest) -> ToolRequest,
    ) {
        val current = record.value.lastMessage ?: return
        val parts = current.kind.fold(
            ifSystem = { null },
            ifUser = { null },
            ifAssistant = { it },
        ) ?: return
        val updated = current.copy(
            kind = TaskMessage.Kind.Assistant(
                parts = parts.map { part ->
                    part.foldRaw(
                        ifText = { it },
                        ifToolRequest = { transform(it) },
                    )
                }
            )
        )
        db.updateMessage(
            taskId = id,
            message = updated,
        )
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
            ifSystem = { waitingForLLM() },
            ifUser = { waitingForLLM() },
            ifAssistant = { parts ->
                val requests = parts.filterIsInstance<ToolRequest>()
                val awaitingDecision = requests.mapNotNull { request ->
                    request.kind.foldRaw(
                        ifSafe = { null },
                        ifUnsafe = { kind ->
                            kind.state.fold(
                                ifAwaitingDecision = { KeyValue(request.id, kind.call) },
                                ifAwaitingExecution = { null },
                                ifDenied = { null },
                                ifExecuted = { null },
                            )
                        },
                    )
                }
                val awaitingExecution = requests.mapNotNull { request ->
                    request.kind.foldRaw(
                        ifSafe = { kind ->
                            kind.state.fold(
                                ifAwaitingExecution = { KeyValue(request.id, kind.call) },
                                ifExecuted = { null },
                            )
                        },
                        ifUnsafe = { kind ->
                            kind.state.fold(
                                ifAwaitingDecision = { null },
                                ifAwaitingExecution = { KeyValue(request.id, kind.call) },
                                ifDenied = { null },
                                ifExecuted = { null },
                            )
                        },
                    )
                }
                when {
                    requests.isEmpty() -> waitingForUserAnswer(archive)

                    awaitingDecision.isNotEmpty() -> TaskState.WaitingForUser(
                        archive = archive,
                        reason = UserWaitingReason.ToolCallApproving(
                            toolsToApprove = awaitingDecision.toNonEmptyListOrThrow(),
                            approveToolCalls = { ids -> approveToolCalls(ids) },
                            denyToolCalls = { idReasons -> denyToolCalls(idReasons) },
                        ),
                    )

                    awaitingExecution.isNotEmpty() -> TaskState.WaitingForTools(
                        toolsToExecute = awaitingExecution.toNonEmptyListOrThrow(),
                        addToolsResults = { results -> addToolsResults(results) },
                    )

                    else -> waitingForLLM()
                }
            },
        )
    }

    private fun waitingForUserAnswer(
        archive: suspend () -> Unit,
    ): TaskState = TaskState.WaitingForUser(
        archive = archive,
        reason = UserWaitingReason.Answer(
            addUserAnswer = { message ->
                addUserMessage(nonEmptyListOf(TextPart(message)))
            },
        ),
    )

    private fun waitingForLLM(): TaskState = TaskState.WaitingForLLM(
        addLLMAnswer = { answer ->
            addAssistantMessage(nonEmptyListOf(TaskMessage.ResponsePart.Text(answer)))
        },
        requestTools = { calls ->
            addAssistantMessage(
                calls.map { call -> call.toToolRequest() }
            )
        },
    )

    @Suppress("UNCHECKED_CAST")
    private fun KeyValue<ToolCall.Id, ToolCall<*>>.toToolRequest(): ToolRequest = ToolRequest(
        id = key,
        kind = value.tool.safeness.fold(
            ifSafe = {
                ToolRequest.Kind.Safe(
                    call = value as ToolCall<ToolSafeness.Safe>,
                    state = SafeToolRequestState.AwaitingExecution,
                )
            },
            ifUnsafe = {
                ToolRequest.Kind.Unsafe(
                    call = value as ToolCall<ToolSafeness.Unsafe>,
                    state = UnsafeToolRequestState.AwaitingDecision,
                )
            },
        ),
    )
}
