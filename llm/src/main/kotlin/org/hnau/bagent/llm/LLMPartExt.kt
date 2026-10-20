package org.hnau.bagent.llm

import ai.koog.prompt.message.MessagePart
import kotlinx.serialization.json.JsonObject
import org.hnau.bagent.dto.message.Message
import org.hnau.bagent.dto.message.ReasoningInfo
import org.hnau.bagent.dto.message.ToolRequest
import org.hnau.bagent.dto.plugin.tool.JsonContent
import org.hnau.bagent.dto.plugin.tool.ToolCall
import org.hnau.bagent.dto.plugin.tool.ToolId
import org.hnau.bagent.dto.task.TaskState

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

    is MessagePart.Reasoning -> TaskState.LLM.Part.Reasoning(
        reasoning = ReasoningInfo(
            content = content,
            summary = summary.orEmpty(),
            encrypted = encrypted,
            id = id,
        ),
    )

    is MessagePart.Tool.Result -> error("Unexpected tool result in assistant response: $this")
    is MessagePart.Attachment -> error("Attachments are not supported: $this")
}

private fun JsonObject.toArguments(): Map<String, JsonContent> = mapValues { (_, element) ->
    JsonContent(element.toString())
}
