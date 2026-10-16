@file:UseSerializers(
    NonEmptyListSerializer::class,
)

package org.hnau.bagent.processor.message

import arrow.core.NonEmptyList
import arrow.core.serialization.NonEmptyListSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import org.hnau.bagent.processor.plugin.tool.ToolResponse
import org.hnau.bagent.processor.plugin.tool.fold
import org.hnau.bagent.processor.task.Timestamp
import org.hnau.commons.gen.fold.annotations.Fold

data class TaskMessage(
    val timestamp: Timestamp,
    val kind: Kind,
) {

    @Fold
    @Serializable
    sealed interface Kind {

        @Serializable
        @SerialName("request")
        data class Request(
            val parts: NonEmptyList<TextPart>,
            val role: RequestRole,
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
        data class ToolRequestRecord private constructor(
            val request: ToolRequest,
            val state: State,
        ) : ResponsePart {

            @Fold
            @Serializable
            sealed interface State {

                @Serializable
                @SerialName("awaiting_decision")
                data object AwaitingDecision : State

                @Serializable
                @SerialName("awaiting_execution")
                data object AwaitingExecution : State

                @Serializable
                @SerialName("completed")
                data class Completed(
                    val result: ToolResponse,
                ) : State
            }

            companion object {

                fun createInitial(request: ToolRequest): ToolRequestRecord = ToolRequestRecord(
                    request = request,
                    state = request.call.tool.safeness.fold(
                        ifSafe = { State.AwaitingExecution },
                        ifUnsafe = { State.AwaitingDecision },
                    ),
                )
            }
        }
    }
}
