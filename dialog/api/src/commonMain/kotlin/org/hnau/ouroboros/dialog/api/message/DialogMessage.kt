package org.hnau.ouroboros.dialog.api.message

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.ouroboros.dialog.api.DialogToolId
import org.hnau.ouroboros.dialog.api.ToolCallId

@Fold
@Serializable
sealed interface DialogMessage {

    @Serializable
    @SerialName("request")
    data class Request(
        val role: Role,
        val content: String,
    ) : DialogMessage {

        @Fold
        @Serializable
        enum class Role {

            @SerialName("system")
            System,

            @SerialName("user")
            User,
        }
    }

    @Serializable
    @SerialName("assistant")
    data class Assistant(
        val parts: List<AssistantPart>,
    ) : DialogMessage
}

@Fold
@Serializable
sealed interface AssistantPart {

    @Serializable
    @SerialName("text")
    data class Text(
        val text: String,
    ) : AssistantPart

    @Serializable
    @SerialName("reasoning")
    data class Reasoning(
        val content: List<String>,
        val summary: List<String>? = null,
        val encrypted: String? = null,
        val id: String? = null,
    ) : AssistantPart

    @Serializable
    @SerialName("tool_call")
    data class ToolCall(
        val callId: ToolCallId,
        val toolId: DialogToolId,
        val arguments: JsonElement,
        val result: DialogToolResult? = null,
    ) : AssistantPart
}

@Serializable
data class DialogToolResult(
    val content: String,
    val isError: Boolean,
)
