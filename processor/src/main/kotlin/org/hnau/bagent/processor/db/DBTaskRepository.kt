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
import org.hnau.bagent.processor.dto.fold
import org.hnau.bagent.processor.dto.plugin.tool.ToolCall
import org.hnau.bagent.processor.dto.plugin.tool.ToolResponse
import org.hnau.bagent.processor.dto.plugin.tool.ToolSafeness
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

    private val approvedToolCalls = MutableStateFlow<Set<ToolCall.Id>>(emptySet())

    val state: StateFlow<TaskState> = derivedStateFlowOf(scope) {
        record.state.toTaskState(
            approvedToolCalls = approvedToolCalls.state,
        )
    }

    private suspend fun addMessage(message: TaskMessage) {
        db.appendMessage(
            taskId = id,
            message = message,
        )
        record.update { it.copy(lastMessage = message) }
    }

    private suspend fun addUserMessage(parts: NonEmptyList<TaskMessage.RequestPart>) {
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

    private fun TaskRecord.toTaskState(
        approvedToolCalls: Set<ToolCall.Id>,
    ): TaskState {
        val archive: suspend () -> Unit = { setArchived(true) }
        val unarchive: suspend () -> Unit = { setArchived(false) }

        if (isArchived) {
            return TaskState.Archived(unarchive = unarchive)
        }

        val waitingForUserAnswer = TaskState.WaitingForUser(
            archive = archive,
            reason = UserWaitingReason.Answer(
                addUserAnswer = { message ->
                    addUserMessage(nonEmptyListOf(TaskMessage.RequestPart.Text(message)))
                },
            ),
        )

        val waitingForLLM = TaskState.WaitingForLLM(
            addLLMAnswer = { answer ->
                addAssistantMessage(nonEmptyListOf(TaskMessage.ResponsePart.Text(answer)))
            },
            requestTools = { calls ->
                addAssistantMessage(
                    calls.map { call ->
                        TaskMessage.ResponsePart.ToolRequest(
                            id = call.key,
                            call = call.value,
                        )
                    }
                )
            },
        )

        val message = lastMessage
            ?: return waitingForUserAnswer

        return message.kind.fold(
            ifSystem = { waitingForLLM },
            ifUser = { waitingForLLM },
            ifAssistant = { parts ->
                val toolCalls = parts
                    .filterIsInstance<TaskMessage.ResponsePart.ToolRequest>()
                    .map { KeyValue(it.id, it.call) }
                when (toolCalls.isEmpty()) {
                    true -> waitingForUserAnswer

                    false -> toolCalls
                        .toNonEmptyListOrThrow()
                        .toToolsState(
                            archive = archive,
                            approvedToolCalls = approvedToolCalls,
                        )
                }
            },
        )
    }

    private fun NonEmptyList<KeyValue<ToolCall.Id, ToolCall>>.toToolsState(
        archive: suspend () -> Unit,
        approvedToolCalls: Set<ToolCall.Id>,
    ): TaskState {
        val awaitingApproving = filter { call ->
            call.value.tool.safeness == ToolSafeness.Unsafe && call.key !in approvedToolCalls
        }

        return when (awaitingApproving.isEmpty()) {
            true -> TaskState.WaitingForTools(
                toolsToExecute = this,
                addToolsResults = { results ->
                    addUserMessage(
                        results.map { result ->
                            TaskMessage.RequestPart.ToolResult(
                                id = result.key,
                                response = result.value,
                            )
                        }
                    )
                },
            )

            false -> TaskState.WaitingForUser(
                archive = archive,
                reason = UserWaitingReason.ToolCallApproving(
                    toolsToApprove = awaitingApproving.toNonEmptyListOrThrow(),
                    approveToolCalls = { ids -> approveToolCalls(ids) },
                    denyToolCalls = { denials ->
                        addUserMessage(
                            denials
                                .toList()
                                .map { denial ->
                                    TaskMessage.RequestPart.ToolResult(
                                        id = denial.key,
                                        response = ToolResponse(
                                            output = denial.value,
                                            isError = true,
                                        ),
                                    )
                                }
                                .toNonEmptyListOrThrow()
                        )
                    },
                ),
            )
        }
    }

    private fun approveToolCalls(
        ids: NonEmptySet<ToolCall.Id>,
    ) {
        approvedToolCalls.update { it + ids }
    }
}
