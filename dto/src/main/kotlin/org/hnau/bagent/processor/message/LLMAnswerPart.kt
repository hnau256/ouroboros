package org.hnau.bagent.processor.message

import org.hnau.commons.gen.fold.annotations.Fold

@Fold
sealed interface LLMAnswerPart {

    data class Text(
        val message: Message,
    ) : LLMAnswerPart

    data class ToolCallPart(
        val request: ToolRequest,
    ) : LLMAnswerPart
}
