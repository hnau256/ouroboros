package org.hnau.bagent.llm

import ai.koog.prompt.Prompt
import ai.koog.prompt.executor.clients.LLMClient
import ai.koog.prompt.executor.clients.deepseek.DeepSeekLLMClient
import ai.koog.prompt.executor.clients.deepseek.DeepSeekModels
import ai.koog.prompt.executor.ollama.client.OllamaClient
import ai.koog.prompt.executor.ollama.client.toLLModel
import ai.koog.prompt.llm.DeepSeekLLMProvider
import ai.koog.prompt.llm.LLModel
import ai.koog.prompt.message.MessagePart
import ai.koog.prompt.message.RequestMetaInfo
import ai.koog.prompt.message.ResponseMetaInfo
import arrow.core.NonEmptyList
import arrow.core.nonEmptyListOf
import arrow.core.toNonEmptyListOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.message.Message
import org.hnau.bagent.dto.message.TaskMessage
import org.hnau.bagent.dto.message.ToolRequest
import org.hnau.bagent.dto.message.fold
import org.hnau.bagent.dto.message.foldRaw
import org.hnau.bagent.dto.plugin.tool.JsonContent
import org.hnau.bagent.dto.plugin.tool.ToolCall
import org.hnau.bagent.dto.plugin.tool.ToolId
import org.hnau.bagent.dto.task.TaskState
import org.hnau.bagent.dto.task.Timestamp
import org.hnau.commons.kotlin.KeyValue
import ai.koog.prompt.message.Message as KoogMessage
import kotlin.time.Instant
import kotlin.uuid.Uuid

private const val NoConfigMessage = "LLM не настроен: отсутствует конфигурация подключения"
private const val ErrorPrefix = "Ошибка при обращении к LLM: "
private const val ToolNotExecutedMessage = "ошибка выполнения инструмента"
private const val EmptyAnswerMessage = "LLM вернул пустой ответ"

class KoogLLMProcessor : LLMProcessor {

    override suspend fun answer(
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

internal fun MessagePart.toLLMPart(): TaskState.LLM.Part = when (this) {
    is MessagePart.Text -> TaskState.LLM.Part.Text(
        message = Message(text),
    )

    is MessagePart.Tool.Call -> TaskState.LLM.Part.ToolCallPart(
        request = ToolRequest(
            id = ToolCall.Id(
                id ?: error("Tool call id is missing"),
            ),
            call = ToolCall(
                tool = ToolId.stringMapper.direct(tool),
                arguments = argsJson.toArguments(),
            ),
        )
    )

    is MessagePart.Tool.Result -> error("Unexpected tool result in assistant response: $this")
    is MessagePart.Attachment -> error("Attachments are not supported: $this")
    is MessagePart.Reasoning -> error("Reasoning is not supported: $this")
}

private fun resolveDeepSeekModel(
    id: String,
): LLModel = DeepSeekModels.models
    .firstOrNull { it.id == id }
    ?: LLModel(
        provider = DeepSeekLLMProvider,
        id = id,
    )

private suspend fun LLMConnectionConfig.createClientWithModel(): KeyValue<LLMClient, LLModel> =
    when (this) {
        is LLMConnectionConfig.DeepSeek -> KeyValue(
            key = DeepSeekLLMClient(
                apiKey = apiKey.value,
            ),
            value = model
                ?.let(::resolveDeepSeekModel)
                ?: DeepSeekModels.DeepSeekV4Flash,
        )

        is LLMConnectionConfig.Ollama -> {
            val baseUrl = url ?: OllamaClient.DEFAULT_BASE_URL
            val client = OllamaClient(
                baseUrl = baseUrl,
            )
            val modelCard = client.getModelOrNull(name = model)
                ?: error("Model '$model' is not available in Ollama at $baseUrl")
            KeyValue(
                key = client,
                value = modelCard.toLLModel(),
            )
        }
    }

internal fun List<KeyValue<Timestamp, TaskMessage>>.toKoogMessages(): List<KoogMessage> =
    flatMap { (timestamp, message) ->
        message.toKoogMessages(timestamp = timestamp)
    }

private fun TaskMessage.toKoogMessages(
    timestamp: Timestamp,
): List<KoogMessage> = foldRaw(
    ifRequest = { request -> request.toKoogMessages(timestamp = timestamp) },
    ifAssistant = { assistant -> assistant.toKoogMessages(timestamp = timestamp) },
)

private fun TaskMessage.Request.toKoogMessages(
    timestamp: Timestamp,
): List<KoogMessage> {
    val metaInfo = RequestMetaInfo(timestamp = timestamp.instant)
    val content = parts.joinToString(separator = "\n") { it.text }
    return listOf(
        role.fold(
            ifSystem = { KoogMessage.System(content = content, metaInfo = metaInfo) },
            ifUser = { KoogMessage.User(content = content, metaInfo = metaInfo) },
        )
    )
}

private fun TaskMessage.Assistant.toKoogMessages(
    timestamp: Timestamp,
): List<KoogMessage> {
    val instant = timestamp.instant

    val text = parts
        .mapNotNull { part ->
            part.foldRaw(
                ifText = { it.message.text },
                ifTool = { null },
            )
        }
        .joinToString(separator = "\n")

    val tools = parts.mapNotNull { part ->
        part.foldRaw(
            ifText = { null },
            ifTool = { it },
        )
    }

    val assistantMessage = KoogMessage.Assistant(
        parts = buildList {
            if (text.isNotEmpty()) {
                add(MessagePart.Text(text = text))
            }
            tools.forEach { tool ->
                add(
                    MessagePart.Tool.Call(
                        id = tool.request.id.id,
                        tool = tool.request.call.tool.let(ToolId.stringMapper.reverse),
                        args = tool.request.call.arguments.toJsonObject(),
                    )
                )
            }
        },
        metaInfo = ResponseMetaInfo(timestamp = instant),
    )

    if (tools.isEmpty()) {
        return listOf(assistantMessage)
    }

    return listOf(
        assistantMessage,
        KoogMessage.User(
            parts = tools.map { tool ->
                val (output, isError) = tool.state.fold(
                    ifAwaitingDecision = { ToolNotExecutedMessage to true },
                    ifAwaitingExecution = { ToolNotExecutedMessage to true },
                    ifCompleted = { result -> result.output to result.isError },
                )
                MessagePart.Tool.Result(
                    id = tool.request.id.id,
                    tool = tool.request.call.tool.let(ToolId.stringMapper.reverse),
                    output = output,
                    isError = isError,
                )
            },
            metaInfo = RequestMetaInfo(timestamp = instant),
        ),
    )
}

private fun Map<String, JsonContent>.toJsonObject(): JsonObject = JsonObject(
    mapValues { (_, content) -> content.toJsonElement() }
)

private fun JsonObject.toArguments(): Map<String, JsonContent> = mapValues { (_, element) ->
    JsonContent(element.toString())
}

private fun JsonContent.toJsonElement(): JsonElement = Json.parseToJsonElement(json)

private val Timestamp.instant: Instant
    get() = Timestamp.instantMapper.reverse(this)
