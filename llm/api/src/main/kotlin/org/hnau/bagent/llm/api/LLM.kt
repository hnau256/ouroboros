package org.hnau.bagent.llm.api

import arrow.core.Either
import arrow.core.NonEmptyList
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.markdown.MarkDown

interface LLM {

    suspend fun request(
        config: LLMConnectionConfig,
        messages: NonEmptyList<LLMMessage>,
        tools: List<ToolDescriptor>,
    ): Either<MarkDown, NonEmptyList<LLMAnswerPart>>
}
