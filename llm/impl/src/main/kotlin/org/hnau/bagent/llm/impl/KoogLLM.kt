package org.hnau.bagent.llm.impl

import ai.koog.prompt.Prompt
import arrow.core.Either
import arrow.core.NonEmptyList
import arrow.core.flatMap
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.llm.api.LLM
import org.hnau.bagent.llm.api.LLMAnswerPart
import org.hnau.bagent.llm.api.LLMMessage
import org.hnau.bagent.llm.api.ToolDescriptor
import org.hnau.commons.gen.pipe.annotations.Pipe
import kotlin.uuid.Uuid

class KoogLLM(
    private val dependencies: Dependencies,
) : LLM {

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val emptyAnswer: String,
        val requestFailed: (reason: String?) -> String,
    )

    override suspend fun request(
        config: LLMConnectionConfig,
        messages: NonEmptyList<LLMMessage>,
        tools: List<ToolDescriptor>,
    ): Either<MarkDown, NonEmptyList<LLMAnswerPart>> = Either
        .catch {
            val (client, model) = config.createClientWithModel()
            try {
                client.execute(
                    prompt = Prompt(
                        messages = messages.toKoogMessages(),
                        id = Uuid.random().toString(),
                    ),
                    model = model,
                    tools = tools.map(ToolDescriptor::toKoogToolDescriptor),
                )
            } finally {
                client.close()
            }
        }
        .mapLeft { error -> MarkDown(dependencies.strings.requestFailed(error.message)) }
        .flatMap { answer -> answer.toLLMAnswerParts(dependencies.strings) }
}
