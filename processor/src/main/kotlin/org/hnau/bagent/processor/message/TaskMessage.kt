@file:UseSerializers(
    NonEmptyListSerializer::class,
)

package org.hnau.bagent.processor.message

import arrow.core.NonEmptyList
import arrow.core.serialization.NonEmptyListSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import org.hnau.bagent.processor.plugin.tool.ToolCall
import org.hnau.bagent.processor.plugin.tool.ToolResponse
import org.hnau.bagent.processor.plugin.tool.ToolSafeness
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
    @Serializable
    sealed interface Kind {

        @Serializable
        @SerialName("system")
        data class System(
            val parts: NonEmptyList<TextPart>,
        ) : Kind

        @Serializable
        @SerialName("user")
        data class User(
            val part: TextPart,
        ) : Kind

        @Serializable
        @SerialName("assistant")
        data class Assistant(
            val parts: NonEmptyList<ResponsePart>,
        ) : Kind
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
            val kind: Kind,
        ) : ResponsePart {

            @Fold
            @Serializable
            sealed interface Kind {

                @Serializable
                @SerialName("safe")
                data class Safe(
                    val call: ToolCall<ToolSafeness.Safe>,
                    val state: SafeToolRequestState,
                ) : Kind

                @Serializable
                @SerialName("unsafe")
                data class Unsafe(
                    val call: ToolCall<ToolSafeness.Unsafe>,
                    val state: UnsafeToolRequestState,
                ) : Kind
            }
        }
    }

    @Fold
    @Serializable
    sealed interface SafeToolRequestState {

        @Serializable
        @SerialName("awaiting_execution")
        data object AwaitingExecution : SafeToolRequestState

        @Serializable
        @SerialName("executed")
        data class Executed(
            val result: ToolResponse,
        ) : SafeToolRequestState
    }

    @Fold
    @Serializable
    sealed interface UnsafeToolRequestState {

        @Serializable
        @SerialName("awaiting_decision")
        data object AwaitingDecision : UnsafeToolRequestState

        @Serializable
        @SerialName("denied")
        data class Denied(
            val reason: String,
        ) : UnsafeToolRequestState

        @Serializable
        @SerialName("awaiting_execution")
        data object AwaitingExecution : UnsafeToolRequestState

        @Serializable
        @SerialName("executed")
        data class Executed(
            val result: ToolResponse,
        ) : UnsafeToolRequestState
    }
}
