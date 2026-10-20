@file:UseSerializers(
    NonEmptyListSerializer::class,
)

package org.hnau.bagent.dto.message

import arrow.core.NonEmptyList
import arrow.core.serialization.NonEmptyListSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import org.hnau.bagent.dto.plugin.tool.ToolResponse
import org.hnau.bagent.dto.plugin.tool.fold
import org.hnau.commons.gen.fold.annotations.Fold

@Fold
@Serializable
sealed interface TaskMessage {

    @Serializable
    @SerialName("request")
    data class Request(
        val parts: NonEmptyList<Message>,
        val role: RequestRole,
    ) : TaskMessage

    @Serializable
    @SerialName("assistant")
    data class Assistant(
        val parts: NonEmptyList<Part>,
    ) : TaskMessage {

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
                val content: List<String>,
                val summary: List<String>,
                val encrypted: String?,
                val id: String?,
            ) : Part

            @Serializable
            @SerialName("tool_request")
            data class Tool private constructor(
                val request: ToolRequest,
                val state: State,
            ) : Part {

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

                    fun createInitial(
                        request: ToolRequest,
                    ): Tool = Tool(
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
}
