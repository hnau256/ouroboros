package org.hnau.bagent.processor.task

import arrow.core.NonEmptyList
import arrow.core.NonEmptySet
import org.hnau.bagent.processor.message.Message
import org.hnau.bagent.processor.plugin.tool.ToolCall
import org.hnau.bagent.processor.plugin.tool.ToolSafeness
import org.hnau.commons.kotlin.KeyValue

sealed interface UserWaitingReason {

    data class Answer(
        val addUserAnswer: suspend (Message) -> Unit,
    ) : UserWaitingReason

    data class ToolCallApproving(
        val toolsToApprove: NonEmptyList<KeyValue<ToolCall.Id, ToolCall<ToolSafeness.Unsafe>>>,
        val approveToolCalls: suspend (NonEmptySet<ToolCall.Id>) -> Unit,
        val denyToolCalls: suspend (NonEmptySet<KeyValue<ToolCall.Id, String>>) -> Unit,
    ) : UserWaitingReason
}