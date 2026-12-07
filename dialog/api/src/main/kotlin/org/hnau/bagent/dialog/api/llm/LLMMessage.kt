package org.hnau.bagent.dialog.api.llm

import arrow.core.NonEmptyList
import org.hnau.bagent.dialog.api.message.RequestMessage
import org.hnau.bagent.dialog.api.tool.ToolCallId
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
