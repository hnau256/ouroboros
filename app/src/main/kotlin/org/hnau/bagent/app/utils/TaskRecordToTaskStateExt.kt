package org.hnau.bagent.app.utils

import arrow.core.nonEmptyListOf
import arrow.core.toNonEmptyListOrNull
import org.hnau.bagent.db.TaskMediator
import org.hnau.bagent.dto.message.RequestRole
import org.hnau.bagent.dto.message.TaskMessage
import org.hnau.bagent.dto.message.fold
import org.hnau.bagent.dto.message.foldRaw
import org.hnau.bagent.dto.plugin.tool.ToolResponse
import org.hnau.bagent.dto.task.TaskRecord
import org.hnau.bagent.dto.task.TaskState
import org.hnau.bagent.dto.task.fold
import org.hnau.commons.kotlin.foldNullable

internal fun TaskRecord.toTaskState(
    taskMediator: TaskMediator,
): TaskState {

    if (isArchived) {
        return TaskState.Archived
    }

    fun createLLMState(): TaskState.LLM = TaskState.LLM(
        addLLMAnswer = { parts ->
            taskMediator.addNewMessage(
                TaskMessage.Assistant(
                    parts = parts.map { part ->
                        part.fold(
                            ifText = TaskMessage.Assistant.Part::Text,
                            ifReasoning = { content, summary, encrypted, id ->
                                TaskMessage.Assistant.Part.Reasoning(
                                    content = content,
                                    summary = summary,
                                    encrypted = encrypted,
                                    id = id,
                                )
                            },
                            ifToolCallPart = TaskMessage.Assistant.Part.Tool::createInitial,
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
                        ifReasoning = { null },
                        ifTool = { tool -> tool },
                    )
                }
                .toNonEmptyListOrNull()
                ?: return@foldRaw TaskState.User(
                    addMessage = { message ->
                        taskMediator.addNewMessage(
                            TaskMessage.Request(
                                parts = nonEmptyListOf(message),
                                role = RequestRole.User,
                            )
                        )
                    }
                )

            suspend fun updateAssistantMessage(
                update: TaskMessage.Assistant.() -> TaskMessage.Assistant,
            ) {
                taskMediator.updateLastMessage {
                    foldRaw(
                        ifAssistant = { assistant -> assistant.run(update) },
                        ifRequest = { request -> request },
                    )
                }
            }

            toolsParts
                .mapNotNull { currentPart ->
                    currentPart
                        .foldRaw(
                            ifText = { null },
                            ifReasoning = { null },
                            ifTool = { toolRequestRecord ->

                                suspend fun setToolRequestState(
                                    state: TaskMessage.Assistant.Part.Tool.State,
                                ) {
                                    updateAssistantMessage {
                                        copy(
                                            parts = parts.map { part ->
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
                                                        TaskMessage.Assistant.Part.Tool.State.Completed(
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
                                                        TaskMessage.Assistant.Part.Tool.State.AwaitingExecution
                                                    )
                                                },
                                                decline = { reason ->
                                                    setToolRequestState(
                                                        TaskMessage.Assistant.Part.Tool.State.Completed(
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