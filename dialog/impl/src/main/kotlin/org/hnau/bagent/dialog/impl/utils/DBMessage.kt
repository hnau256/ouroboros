@file:UseSerializers(
    NonEmptyListSerializer::class,
)

package org.hnau.bagent.dialog.impl.utils

import arrow.core.NonEmptyList
import arrow.core.nonEmptyListOf
import arrow.core.serialization.NonEmptyListSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import org.hnau.bagent.dialog.api.DialogMessage
import org.hnau.bagent.dialog.api.tool.ToolDefinition
import org.hnau.bagent.dialog.api.tool.ToolState
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.llm.api.LLMAnswerPart
import org.hnau.bagent.llm.api.LLMMessage
import org.hnau.bagent.llm.api.fold
import org.hnau.bagent.llm.api.message.Message
import org.hnau.bagent.llm.api.message.ReasoningInfo
import org.hnau.bagent.llm.api.message.RequestMessage
import org.hnau.bagent.llm.api.tool.ToolCallId
import org.hnau.bagent.llm.api.tool.ToolId
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.foldNullable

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
    tools: Map<ToolId, ToolDefinition<*, *, *, *, *>>,
): DialogMessage = fold(
    ifRequest = DialogMessage::Request,
    ifAssistant = { parts ->
        DialogMessage.Assistant(
            parts = parts.map { part -> part.toDialogMessagePart(tools) },
        )
    },
)

private fun DBMessage.Assistant.Part.toDialogMessagePart(
    tools: Map<ToolId, ToolDefinition<*, *, *, *, *>>,
): DialogMessage.Assistant.Part = fold(
    ifText = DialogMessage.Assistant.Part::Text,
    ifReasoning = DialogMessage.Assistant.Part::Reasoning,
    ifTool = { callId, id, arguments, state ->
        val tool = tools[id]
        DialogMessage.Assistant.Part.Tool(
            callId = callId,
            id = id,
            arguments = tool.foldNullable(
                ifNull = { jsonBlock(arguments) },
                ifNotNull = { tool -> tool.describeArgumentsJson(arguments) },
            ),
            state = state.toToolState(tool),
        )
    },
)

internal fun DBMessage.toLLMMessages(
    tools: Map<ToolId, ToolDefinition<*, *, *, *, *>>,
): NonEmptyList<LLMMessage> = fold(
    ifRequest = { message -> nonEmptyListOf<LLMMessage>(LLMMessage.Request(message)) },
    ifAssistant = { parts ->
        val assistant = LLMMessage.Assistant(
            parts = parts.map(DBMessage.Assistant.Part::toLLMAnswerPart),
        )
        val results = parts
            .mapNotNull(DBMessage.Assistant.Part::toolOrNull)
            .mapNotNull { part ->
                part.state.fold(
                    ifInProgress = { null },
                    ifCompleted = { result -> part.toLLMToolResult(result, tools[part.id]) },
                )
            }
        nonEmptyListOf<LLMMessage>(assistant) + results
    },
)

private fun DBMessage.Assistant.Part.toLLMAnswerPart(): LLMAnswerPart = fold(
    ifText = LLMAnswerPart::Text,
    ifReasoning = LLMAnswerPart::Reasoning,
    ifTool = { callId, id, arguments, _ ->
        LLMAnswerPart.ToolCall(
            callId = callId,
            toolId = id,
            arguments = arguments,
        )
    },
)

internal fun DBMessage.Assistant.Part.toolOrNull(): DBMessage.Assistant.Part.Tool? = foldRaw(
    ifText = { null },
    ifReasoning = { null },
    ifTool = { tool -> tool },
)

internal fun DBMessage.assistantOrNull(): DBMessage.Assistant? = foldRaw(
    ifRequest = { null },
    ifAssistant = { assistant -> assistant },
)

private fun DBToolState.toToolState(
    tool: ToolDefinition<*, *, *, *, *>?,
): ToolState = ToolState(
    description = tool.foldNullable(
        ifNull = { describeWithoutTool() },
        ifNotNull = { tool -> tool.describeStateJson(this) },
    ),
    type = fold(
        ifInProgress = { ToolState.Type.InProgress },
        ifCompleted = { result ->
            result.fold(
                ifSuccess = { ToolState.Type.Success },
                ifError = { ToolState.Type.Error },
                ifSystemError = { ToolState.Type.Error },
            )
        },
    ),
)

private fun DBToolState.describeWithoutTool(): MarkDown = fold(
    ifInProgress = { state -> jsonBlock(state.toString()) },
    ifCompleted = { result ->
        result.fold(
            ifSuccess = { result -> jsonBlock(result.toString()) },
            ifError = { error -> jsonBlock(error.toString()) },
            ifSystemError = ::MarkDown,
        )
    },
)

private fun DBMessage.Assistant.Part.Tool.toLLMToolResult(
    result: DBToolResult,
    tool: ToolDefinition<*, *, *, *, *>?,
): LLMMessage.ToolResult = result.fold(
    ifSuccess = { result ->
        LLMMessage.ToolResult(
            callId = callId,
            toolId = id,
            content = tool.foldNullable(
                ifNull = { result.toString() },
                ifNotNull = { tool -> tool.resultToLLMJson(result) },
            ),
            type = LLMMessage.ToolResult.Type.Success,
        )
    },
    ifError = { error ->
        LLMMessage.ToolResult(
            callId = callId,
            toolId = id,
            content = tool.foldNullable(
                ifNull = { error.toString() },
                ifNotNull = { tool -> tool.errorToLLMJson(error) },
            ),
            type = LLMMessage.ToolResult.Type.Error,
        )
    },
    ifSystemError = { message ->
        LLMMessage.ToolResult(
            callId = callId,
            toolId = id,
            content = message,
            type = LLMMessage.ToolResult.Type.Error,
        )
    },
)

internal fun DBMessage.withToolState(
    callId: ToolCallId,
    state: DBToolState,
): DBMessage = foldRaw(
    ifRequest = { request -> request },
    ifAssistant = { assistant ->
        assistant.copy(
            parts = assistant.parts.map { part ->
                part.foldRaw(
                    ifText = { text -> text },
                    ifReasoning = { reasoning -> reasoning },
                    ifTool = { tool ->
                        (tool.callId == callId).foldBoolean(
                            ifTrue = { tool.copy(state = state) },
                            ifFalse = { tool },
                        )
                    },
                )
            }
        )
    },
)

internal fun LLMAnswerPart.toDBPart(
    tools: Map<ToolId, ToolDefinition<*, *, *, *, *>>,
): DBMessage.Assistant.Part = fold(
    ifText = DBMessage.Assistant.Part::Text,
    ifReasoning = DBMessage.Assistant.Part::Reasoning,
    ifToolCall = { callId, toolId, arguments ->
        DBMessage.Assistant.Part.Tool(
            callId = callId,
            id = toolId,
            arguments = arguments,
            state = tools[toolId].foldNullable(
                ifNull = { DBToolState.Completed(DBToolResult.SystemError("Unknown tool: ${toolId.id}")) },
                ifNotNull = { tool -> tool.start(arguments) },
            ),
        )
    },
)

internal fun DBToolState.inProgressOrNull(): DBToolState.InProgress? = foldRaw(
    ifInProgress = { inProgress -> inProgress },
    ifCompleted = { null },
)
