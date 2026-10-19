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
import org.hnau.commons.kotlin.KeyValue
import kotlin.uuid.Uuid

private const val NoConfigMessage = "LLM не настроен: отсутствует конфигурация подключения"
private const val ErrorPrefix = "Ошибка при обращении к LLM: "
private const val EmptyAnswerMessage = "LLM вернул пустой ответ"

class LLMProcessor {

    suspend fun answer(
        config: LLMConnectionConfig?,
        history: List<KeyValue<Timestamp, TaskMessage>>,
    ): NonEmptyList<TaskState.LLM.Part> {
        if (config == null) {
            return answerText(NoConfigMessage)
        }
        return runCatching {
            val (client, model) = config.createClientWithModel()
            try {
                client
                    .execute(
                        prompt = Prompt(
                            messages = history.toKoogMessages(),
                            id = Uuid.random().toString(),
                        ),
                        model = model,
                    )
                    .parts
                    .map(MessagePart::toLLMPart)
                    .toNonEmptyListOrNull()
                    ?: answerText(EmptyAnswerMessage)
            } finally {
                client.close()
            }
        }.getOrElse { error ->
            answerText("$ErrorPrefix${error.message}")
        }
    }
}

private fun answerText(
    text: String,
): NonEmptyList<TaskState.LLM.Part> = nonEmptyListOf(
    TaskState.LLM.Part.Text(
        message = Message(text),
    )
)
