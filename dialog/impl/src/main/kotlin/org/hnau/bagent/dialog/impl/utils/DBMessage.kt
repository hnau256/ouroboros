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
import org.hnau.bagent.dialog.api.tool.ToolCallId
import org.hnau.bagent.dialog.api.tool.ToolId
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

internal fun DBMessage.toDialogMessage(): DialogMessage = when (this) {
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

                is DBMessage.Assistant.Part.Tool -> DialogMessage.Assistant.Part.Tool(
                    callId = part.callId,
                    id = part.id,
                    state = part.state.toToolState(),
                )
            }
        },
    )
}

internal fun DBMessage.toLLMMessages(): List<LLMMessage> = when (this) {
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
                part.state.toLLMToolResult()?.let { result ->
                    LLMMessage.ToolResult(
                        callId = part.callId,
                        result = result,
                    )
                }
            }
        listOf(assistant) + results
    }
}
