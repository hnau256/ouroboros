package org.hnau.bagent.llm.api

import org.hnau.bagent.llm.api.message.Message
import org.hnau.bagent.llm.api.message.ReasoningInfo
import org.hnau.bagent.llm.api.tool.ToolCallId
import org.hnau.bagent.llm.api.tool.ToolId
import org.hnau.commons.gen.fold.annotations.Fold

@Fold
sealed interface LLMAnswerPart {

    data class Text(
        val message: Message,
    ) : LLMAnswerPart

    data class Reasoning(
        val reasoning: ReasoningInfo,
    ) : LLMAnswerPart

    data class ToolCall(
        val callId: ToolCallId,
        val toolId: ToolId,
        val arguments: String,
    ) : LLMAnswerPart
}
