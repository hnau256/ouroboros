package org.hnau.bagent.processor.task

import arrow.core.NonEmptyList
import arrow.core.NonEmptySet
import org.hnau.bagent.processor.message.LLMAnswerPart
import org.hnau.bagent.processor.message.Message
import org.hnau.bagent.processor.plugin.tool.ToolCall
import org.hnau.bagent.processor.plugin.tool.ToolResponse
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.KeyValue

@Fold
sealed interface TaskState {

    data class WaitingForLLM(
        val addLLMAnswer: suspend (NonEmptyList<LLMAnswerPart>) -> Unit,
    ) : TaskState

    data class WaitingForTools(
        val toolsToExecute: NonEmptyList<KeyValue<ToolCall.Id, ToolCall>>,
        val addToolsResults: suspend (NonEmptyList<KeyValue<ToolCall.Id, ToolResponse>>) -> Unit,
    ) : TaskState

    data class WaitingForUser(
        val archive: suspend () -> Unit,
        val reason: Reason,
    ) : TaskState {
        
        sealed interface Reason {

            data class Answer(
                val addUserAnswer: suspend (Message) -> Unit,
            ) : Reason

            data class ToolCallApproving(
                val toolsToApprove: NonEmptyList<KeyValue<ToolCall.Id, ToolCall>>,
                val approveToolCalls: suspend (NonEmptySet<ToolCall.Id>) -> Unit,
                val denyToolCalls: suspend (NonEmptySet<KeyValue<ToolCall.Id, String>>) -> Unit,
            ) : Reason
        }
    }

    data class Archived(
        val unarchive: suspend () -> Unit,
    ) : TaskState
}