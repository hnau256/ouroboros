package org.hnau.bagent.processor.task

import arrow.core.NonEmptyList
import org.hnau.bagent.processor.message.Message
import org.hnau.bagent.processor.plugin.tool.ToolCall
import org.hnau.bagent.processor.plugin.tool.ToolResponse
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.KeyValue

@Fold
sealed interface TaskState {

    data class WaitingForLLM(
        val addLLMAnswer: suspend (Message) -> Unit,
        val requestTools: suspend (NonEmptyList<KeyValue<ToolCall.Id, ToolCall<*>>>) -> Unit,
    ) : TaskState

    data class WaitingForTools(
        val toolsToExecute: NonEmptyList<KeyValue<ToolCall.Id, ToolCall<*>>>,
        val addToolsResults: suspend (NonEmptyList<KeyValue<ToolCall.Id, ToolResponse>>) -> Unit,
    ) : TaskState

    data class WaitingForUser(
        val archive: suspend () -> Unit,
        val reason: UserWaitingReason,
    ) : TaskState

    data class Archived(
        val unarchive: suspend () -> Unit,
    ) : TaskState
}