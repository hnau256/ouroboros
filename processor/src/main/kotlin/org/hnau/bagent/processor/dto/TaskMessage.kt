@file:UseSerializers(
    NonEmptyListSerializer::class,
)

package org.hnau.bagent.processor.dto

import arrow.core.NonEmptyList
import arrow.core.serialization.NonEmptyListSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import org.hnau.bagent.processor.dto.plugin.tool.ToolCall
import org.hnau.bagent.processor.dto.plugin.tool.ToolResponse
import org.hnau.commons.gen.fold.annotations.Fold
import kotlin.time.Instant

data class TaskMessage(
    val timestamp: Instant,
    val kind: Kind,
) {

    val role: MessageRole
        get() = kind.fold(
            ifSystem = { MessageRole.System },
            ifUser = { MessageRole.User },
            ifAssistant = { MessageRole.Assistant },
        )

    @Fold
    sealed interface Kind {

        @Serializable
        data class System(
            val parts: NonEmptyList<RequestPart>,
        ) : Kind

        @Serializable
        data class User(
            val parts: NonEmptyList<RequestPart>,
        ) : Kind

        @Serializable
        data class Assistant(
            val parts: NonEmptyList<ResponsePart>,
        ) : Kind
    }

    @Fold
    @Serializable
    sealed interface RequestPart {

        @Serializable
        @SerialName("text")
        data class Text(
            val message: Message,
        ) : RequestPart

        @Serializable
        @SerialName("tool_result")
        data class ToolResult(
            val id: ToolCall.Id,
            val response: ToolResponse,
        ) : RequestPart
    }

    @Fold
    @Serializable
    sealed interface ResponsePart {

        @Serializable
        @SerialName("text")
        data class Text(
            val message: Message,
        ) : ResponsePart

        @Serializable
        @SerialName("tool_request")
        data class ToolRequest(
            val id: ToolCall.Id,
            val call: ToolCall,
        ) : ResponsePart
    }
}
