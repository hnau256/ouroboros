package org.hnau.bagent.dto.task

import arrow.core.NonEmptyList
import org.hnau.bagent.dto.message.Message
import org.hnau.bagent.dto.message.ToolRequest
import org.hnau.bagent.dto.plugin.tool.ToolCall
import org.hnau.bagent.dto.plugin.tool.ToolResponse
import org.hnau.commons.gen.fold.annotations.Fold

@Fold
sealed interface TaskState {

    data class LLM(
        val addLLMAnswer: suspend (NonEmptyList<Part>) -> Unit,
    ) : TaskState {

        @Fold
        sealed interface Part {

            data class Text(
                val message: Message,
            ) : Part

            data class Reasoning(
                val content: List<String>,
                val summary: List<String>,
                val encrypted: String?,
                val id: String?,
            ) : Part

            data class ToolCallPart(
                val request: ToolRequest,
            ) : Part
        }
        
    }

    data class Tools(
        val tools: NonEmptyList<Tool>,
    ) : TaskState {

        data class Tool(
            val call: ToolCall,
            val state: State,
        ) {

            sealed interface State {

                data class WaitingForApprove(
                    val approve: suspend () -> Unit,
                    val decline: suspend (comment: String) -> Unit,
                ) : State

                data class Executing(
                    val setResponse: suspend (ToolResponse) -> Unit,
                ) : State

                data class Done(
                    val response: ToolResponse,
                ) : State
            }
        }
    }

    data class User(
        val addMessage: suspend (Message) -> Unit,
    ) : TaskState

    data object Archived : TaskState
}