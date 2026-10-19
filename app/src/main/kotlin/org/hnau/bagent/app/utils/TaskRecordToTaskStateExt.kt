package org.hnau.bagent.app.utils

import arrow.core.nonEmptyListOf
import arrow.core.toNonEmptyListOrNull
import org.hnau.bagent.db.TaskMediator
import org.hnau.bagent.dto.message.RequestRole
import org.hnau.bagent.dto.message.TaskMessage
import org.hnau.bagent.dto.message.TextPart
import org.hnau.bagent.dto.message.fold
import org.hnau.bagent.dto.message.foldRaw
import org.hnau.bagent.dto.plugin.tool.ToolResponse
import org.hnau.bagent.dto.task.TaskRecord
import org.hnau.bagent.dto.task.TaskState
import org.hnau.bagent.dto.task.Timestamp
import org.hnau.commons.kotlin.foldNullable

internal fun TaskRecord.toTaskState(
    taskMediator: TaskMediator,
): TaskState {

    if (isArchived) {
        return TaskState.Archived
    }

    suspend fun updateMessage(
        update: TaskMessage.() -> TaskMessage,
    ) {
        taskMediator.saveMessage(
            timestamp = lastMessage.key,
            message = lastMessage.value.run(update),
        )
    }

    suspend fun addMessage(
        message: TaskMessage,
    ) {
        taskMediator.saveMessage(
            timestamp = Timestamp.now(),
            message = message,
        )
    }

    fun createLLMState(): TaskState.LLM = TaskState.LLM(
        addLLMAnswer = { parts ->
            addMessage(
                TaskMessage.Assistant(
                    parts = parts.map { part ->
                        part.fold(
                            ifText = TaskMessage.ResponsePart::Text,
                            ifToolCallPart = TaskMessage.ResponsePart.ToolRequestRecord::createInitial
                        )
                    }
                )
            )
        }
    )

    return lastMessage.value.foldRaw(
        ifAssistant = { assistantMessage ->

            val toolsParts = assistantMessage
                .parts
                .mapNotNull {
                    it.foldRaw(
                        ifText = { null },
                        ifToolRequestRecord = { toolRequest -> toolRequest },
                    )
                }
                .toNonEmptyListOrNull()
                ?: return@foldRaw TaskState.User(
                    addMessage = { message ->
                        addMessage(
                            TaskMessage.Request(
                                parts = nonEmptyListOf(
                                    TextPart(message),
                                ),
                                role = RequestRole.User,
                            )
                        )
                    }
                )

            suspend fun updateAssistantMessage(
                update: TaskMessage.Assistant.() -> TaskMessage.Assistant,
            ) {
                updateMessage {
                    assistantMessage.run(update)
                }
            }

            toolsParts
                .mapNotNull { currentPart ->
                    currentPart
                        .foldRaw(
                            ifText = { null },
                            ifToolRequestRecord = { toolRequestRecord ->

                                suspend fun setToolRequestState(
                                    state: TaskMessage.ResponsePart.ToolRequestRecord.State,
                                ) {
                                    updateAssistantMessage {
                                        copy(
                                            parts = assistantMessage.parts.map { part ->
                                                part
                                                    .takeIf { it === currentPart }
                                                    .foldNullable(
                                                        ifNull = { part },
                                                        ifNotNull = {
                                                            toolRequestRecord.copy(
                                                                state = state,
                                                            )
                                                        }
                                                    )
                                            }
                                        )
                                    }
                                }

                                toolRequestRecord
                                    .state
                                    .fold(
                                        ifCompleted = { null },
                                        ifAwaitingExecution = {
                                            TaskState.Tools.Tool.State.Executing(
                                                setResponse = { result ->
                                                    setToolRequestState(
                                                        TaskMessage.ResponsePart.ToolRequestRecord.State.Completed(
                                                            result = result,
                                                        )
                                                    )
                                                }
                                            )
                                        },
                                        ifAwaitingDecision = {
                                            TaskState.Tools.Tool.State.WaitingForApprove(
                                                approve = {
                                                    setToolRequestState(
                                                        TaskMessage.ResponsePart.ToolRequestRecord.State.AwaitingExecution
                                                    )
                                                },
                                                decline = { reason ->
                                                    setToolRequestState(
                                                        TaskMessage.ResponsePart.ToolRequestRecord.State.Completed(
                                                            result = ToolResponse(
                                                                output = reason,
                                                                isError = true,
                                                            ),
                                                        )
                                                    )
                                                }
                                            )
                                        }
                                    )
                                    ?.let { toolState ->
                                        TaskState.Tools.Tool(
                                            call = toolRequestRecord.request.call,
                                            state = toolState,
                                        )
                                    }
                            }

                        )

                }
                .toNonEmptyListOrNull()
                .foldNullable(
                    ifNull = { createLLMState() },
                    ifNotNull = TaskState::Tools,
                )

        },
        ifRequest = { _ -> createLLMState() }
    )
}