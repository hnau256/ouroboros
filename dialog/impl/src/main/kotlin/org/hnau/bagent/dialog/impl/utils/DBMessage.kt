@file:UseSerializers(
    NonEmptyListSerializer::class,
)

package org.hnau.bagent.dialog.impl.utils

import arrow.core.NonEmptyList
import arrow.core.serialization.NonEmptyListSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import org.hnau.bagent.dialog.api.DialogMessage
import org.hnau.bagent.dialog.api.llm.LLMAnswerPart
import org.hnau.bagent.dialog.api.llm.LLMMessage
import org.hnau.bagent.dialog.api.message.Message
import org.hnau.bagent.dialog.api.message.ReasoningInfo
import org.hnau.bagent.dialog.api.message.RequestMessage
import org.hnau.bagent.dialog.api.tool.DialogTool
import org.hnau.bagent.dialog.api.tool.Tool
import org.hnau.bagent.dialog.api.tool.ToolCallId
import org.hnau.bagent.dialog.api.tool.ToolId
import org.hnau.bagent.dialog.api.tool.ToolState
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.gen.fold.annotations.Fold

@Fold
@Serializable
sealed interface DBMessage {

    @Serializable
    @SerialName("request")
    data class Request(
        val message: RequestMessage,
    ) : DBMessage

    @Serializable
    @SerialName("assistant")
    data class Assistant(
        val parts: NonEmptyList<Part>,
    ) : DBMessage {

        @Fold
        @Serializable
        sealed interface Part {

            @Serializable
            @SerialName("text")
            data class Text(
                val message: Message,
            ) : Part

            @Serializable
            @SerialName("reasoning")
            data class Reasoning(
                val reasoning: ReasoningInfo,
            ) : Part

            @Serializable
            @SerialName("tool")
            data class Tool(
                val callId: ToolCallId,
                val id: ToolId,
                val arguments: String,
                val state: DBToolState,
            ) : Part
        }
    }
}

internal fun DBMessage.toDialogMessage(
    tools: Map<ToolId, Tool<*, *, *, *>>,
): DialogMessage = when (this) {
    is DBMessage.Request -> DialogMessage.Request(
        message = message,
    )

    is DBMessage.Assistant -> DialogMessage.Assistant(
        parts = parts.map { part ->
            when (part) {
                is DBMessage.Assistant.Part.Text -> DialogMessage.Assistant.Part.Text(
                    message = part.message,
                )

                is DBMessage.Assistant.Part.Reasoning -> DialogMessage.Assistant.Part.Reasoning(
                    reasoning = part.reasoning,
                )

                is DBMessage.Assistant.Part.Tool -> {
                    val tool = tools[part.id]
                    DialogMessage.Assistant.Part.Tool(
                        callId = part.callId,
                        id = part.id,
                        arguments = tool
                            ?.describeArgumentsJson(part.arguments)
                            ?: jsonBlock(part.arguments),
                        state = part.state.toToolState(tool),
                    )
                }
            }
        },
    )
}

internal fun DBMessage.toLLMMessages(
    tools: Map<ToolId, Tool<*, *, *, *>>,
): List<LLMMessage> = when (this) {
    is DBMessage.Request -> listOf(
        LLMMessage.Request(
            message = message,
        )
    )

    is DBMessage.Assistant -> {
        val assistant = LLMMessage.Assistant(
            parts = parts.map { part ->
                when (part) {
                    is DBMessage.Assistant.Part.Text -> LLMAnswerPart.Text(
                        message = part.message,
                    )

                    is DBMessage.Assistant.Part.Reasoning -> LLMAnswerPart.Reasoning(
                        reasoning = part.reasoning,
                    )

                    is DBMessage.Assistant.Part.Tool -> LLMAnswerPart.ToolCall(
                        callId = part.callId,
                        toolId = part.id,
                        arguments = part.arguments,
                    )
                }
            },
        )
        val results = parts
            .filterIsInstance<DBMessage.Assistant.Part.Tool>()
            .mapNotNull { part ->
                part.state.toLLMToolResult(tools[part.id])?.let { result ->
                    LLMMessage.ToolResult(
                        callId = part.callId,
                        result = result,
                    )
                }
            }
        listOf(assistant) + results
    }
}

private fun DBToolState.toToolState(
    tool: Tool<*, *, *, *>?,
): ToolState {
    val description = tool?.describeStateJson(this) ?: describeWithoutTool()
    return when (this) {
        is DBToolState.InProgress -> ToolState.InProgress(description)
        is DBToolState.Success -> ToolState.Success(description)
        is DBToolState.Error, is DBToolState.SystemError -> ToolState.Error(description)
    }
}

private fun DBToolState.describeWithoutTool(): MarkDown = when (this) {
    is DBToolState.InProgress -> jsonBlock(state.toString())
    is DBToolState.Success -> jsonBlock(result.toString())
    is DBToolState.Error -> jsonBlock(error.toString())
    is DBToolState.SystemError -> MarkDown(message)
}

private fun DBToolState.toLLMToolResult(
    tool: Tool<*, *, *, *>?,
): LLMMessage.ToolResult.Result? = when (this) {
    is DBToolState.InProgress -> null
    is DBToolState.Success -> LLMMessage.ToolResult.Result.Success(
        output = result.toString(),
    )

    is DBToolState.Error -> LLMMessage.ToolResult.Result.Error(
        error = tool?.errorToLLMJson(error) ?: error.toString(),
    )

    is DBToolState.SystemError -> LLMMessage.ToolResult.Result.Error(
        error = message,
    )
}

internal fun DBMessage.Assistant.withToolState(
    callId: ToolCallId,
    state: DBToolState,
): DBMessage.Assistant? = parts
    .any { part -> part is DBMessage.Assistant.Part.Tool && part.callId == callId }
    .takeIf { it }
    ?.let {
        copy(
            parts = parts.map { part ->
                when {
                    part is DBMessage.Assistant.Part.Tool && part.callId == callId -> part.copy(state = state)
                    else -> part
                }
            }
        )
    }

internal fun DBMessage.Assistant.isAllToolsCompleted(): Boolean = parts
    .filterIsInstance<DBMessage.Assistant.Part.Tool>()
    .none { part -> part.state is DBToolState.InProgress }

internal fun <S> DBMessage.Assistant.reduceDialogState(
    dialogState: S,
    tools: Map<ToolId, DialogTool<S, *, *, *, *>>,
): S = parts
    .filterIsInstance<DBMessage.Assistant.Part.Tool>()
    .fold(dialogState) { dialogState, part ->
        val success = part.state as? DBToolState.Success
        val tool = tools[part.id]
        when {
            success == null || tool == null -> dialogState
            else -> tool.reduceDialogState(dialogState, success.result)
        }
    }

internal fun LLMAnswerPart.toDBPart(
    tools: Map<ToolId, DialogTool<*, *, *, *, *>>,
): DBMessage.Assistant.Part = when (this) {
    is LLMAnswerPart.Text -> DBMessage.Assistant.Part.Text(
        message = message,
    )

    is LLMAnswerPart.Reasoning -> DBMessage.Assistant.Part.Reasoning(
        reasoning = reasoning,
    )

    is LLMAnswerPart.ToolCall -> DBMessage.Assistant.Part.Tool(
        callId = callId,
        id = toolId,
        arguments = arguments,
        state = tools[toolId]
            ?.tool
            ?.start(arguments)
            ?: DBToolState.SystemError("Unknown tool: ${toolId.id}"),
    )
}
