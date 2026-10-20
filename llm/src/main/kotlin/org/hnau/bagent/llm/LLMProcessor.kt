package org.hnau.bagent.llm

import ai.koog.prompt.Prompt
import ai.koog.prompt.message.MessagePart
import arrow.core.NonEmptyList
import arrow.core.nonEmptyListOf
import arrow.core.toNonEmptyListOrNull
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.message.Message
import org.hnau.bagent.dto.message.TaskMessage
import org.hnau.bagent.dto.task.TaskState
import org.hnau.bagent.dto.task.Timestamp
import org.hnau.bagent.i18n.Strings
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import kotlin.uuid.Uuid

class LLMProcessor(
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings

        companion object
    }

    suspend fun answer(
        config: LLMConnectionConfig,
        history: List<KeyValue<Timestamp, TaskMessage>>,
    ): NonEmptyList<TaskState.LLM.Part> = runCatching {
        val (client, model) = config.createClientWithModel()
        try {
            client
                .execute(
                    prompt = Prompt(
                        messages = history.toKoogMessages(
                            strings = dependencies.strings,
                        ),
                        id = Uuid.random().toString(),
                    ),
                    model = model,
                )
                .parts
                .map(MessagePart::toLLMPart)
                .toNonEmptyListOrNull()
                ?: answerText(
                    text = dependencies.strings.llmEmptyAnswer,
                )
        } finally {
            client.close()
        }
    }.getOrElse { error ->
        answerText(
            text = dependencies.strings.llmRequestFailed(error.message),
        )
    }
}

private fun answerText(
    text: String,
): NonEmptyList<TaskState.LLM.Part> = nonEmptyListOf(
    TaskState.LLM.Part.Text(
        message = Message(text),
    )
)
