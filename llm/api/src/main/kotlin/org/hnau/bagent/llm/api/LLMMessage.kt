package org.hnau.bagent.llm.api

import arrow.core.NonEmptyList
import org.hnau.bagent.llm.api.message.RequestMessage
import org.hnau.bagent.llm.api.tool.ToolCallId
import org.hnau.bagent.llm.api.tool.ToolId
import org.hnau.commons.gen.fold.annotations.Fold

@Fold
sealed interface LLMMessage {

    data class Request(
        val message: RequestMessage,
    ) : LLMMessage

    data class Assistant(
        val parts: NonEmptyList<LLMAnswerPart>,
    ) : LLMMessage

    data class ToolResult(
        val callId: ToolCallId,
        val toolId: ToolId,
        val content: String,
        val type: Type,
    ) : LLMMessage {

        @Fold
        enum class Type {
            Success,
            Error,
        }
    }
}
