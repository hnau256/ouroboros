@file:UseSerializers(
    NonEmptyListSerializer::class,
)

package org.hnau.bagent.dialog.api

import arrow.core.NonEmptyList
import arrow.core.serialization.NonEmptyListSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import org.hnau.bagent.dialog.api.message.Message
import org.hnau.bagent.dialog.api.message.ReasoningInfo
import org.hnau.bagent.dialog.api.message.RequestMessage
import org.hnau.bagent.dialog.api.tool.ToolCallId
import org.hnau.bagent.dialog.api.tool.ToolId
import org.hnau.bagent.dialog.api.tool.ToolState
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.gen.fold.annotations.Fold

@Fold
@Serializable
sealed interface DialogMessage {

    @Serializable
    @SerialName("request")
    data class Request(
        val message: RequestMessage,
    ) : DialogMessage

    @Serializable
    @SerialName("assistant")
    data class Assistant(
        val parts: NonEmptyList<Part>,
    ) : DialogMessage {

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
                val arguments: MarkDown,
                val state: ToolState,
            ) : Part
        }
    }
}
