package org.hnau.bagent.processor

import arrow.core.NonEmptyList
import arrow.core.NonEmptySet
import org.hnau.bagent.processor.dto.Message
import org.hnau.bagent.processor.dto.plugin.tool.ToolCall
import org.hnau.bagent.processor.dto.plugin.tool.ToolSafeness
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