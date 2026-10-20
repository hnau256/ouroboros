package org.hnau.bagent.llm

import ai.koog.prompt.message.MessagePart
import ai.koog.prompt.message.RequestMetaInfo
import ai.koog.prompt.message.ResponseMetaInfo
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.hnau.bagent.dto.message.TaskMessage
import org.hnau.bagent.dto.message.fold
import org.hnau.bagent.dto.message.foldRaw
import org.hnau.bagent.dto.plugin.tool.JsonContent
import org.hnau.bagent.dto.plugin.tool.ToolId
import org.hnau.bagent.dto.task.Timestamp
import org.hnau.bagent.i18n.Strings
import org.hnau.commons.kotlin.KeyValue
import ai.koog.prompt.message.Message as KoogMessage
import kotlin.time.Instant

internal fun List<KeyValue<Timestamp, TaskMessage>>.toKoogMessages(
    strings: Strings,
): List<KoogMessage> = flatMap { (timestamp, message) ->
    message.toKoogMessages(
        timestamp = timestamp,
        strings = strings,
    )
}

private fun TaskMessage.toKoogMessages(
    timestamp: Timestamp,
    strings: Strings,
): List<KoogMessage> = foldRaw(
    ifRequest = { request -> request.toKoogMessages(timestamp = timestamp) },
    ifAssistant = { assistant ->
        assistant.toKoogMessages(
            timestamp = timestamp,
            strings = strings,
        )
    },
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
    strings: Strings,
): List<KoogMessage> {
    val instant = timestamp.instant

    val text = parts
        .mapNotNull { part ->
            part.foldRaw(
                ifText = { it.message.text },
                ifReasoning = { null },
                ifTool = { null },
            )
        }
        .joinToString(separator = "\n")

    val reasonings = parts.mapNotNull { part ->
        part.foldRaw(
            ifText = { null },
            ifReasoning = { it.reasoning },
            ifTool = { null },
        )
    }

    val tools = parts.mapNotNull { part ->
        part.foldRaw(
            ifText = { null },
            ifReasoning = { null },
            ifTool = { it },
        )
    }

    val assistantMessage = KoogMessage.Assistant(
        parts = buildList {
            reasonings.forEach { reasoning ->
                add(
                    MessagePart.Reasoning(
                        content = reasoning.content,
                        summary = reasoning.summary,
                        encrypted = reasoning.encrypted,
                        id = reasoning.id,
                    )
                )
            }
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
                    ifAwaitingDecision = { strings.toolsNotExecuted to true },
                    ifAwaitingExecution = { strings.toolsNotExecuted to true },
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

private fun JsonContent.toJsonElement(): JsonElement = Json.parseToJsonElement(json)

private val Timestamp.instant: Instant
    get() = Timestamp.instantMapper.reverse(this)
