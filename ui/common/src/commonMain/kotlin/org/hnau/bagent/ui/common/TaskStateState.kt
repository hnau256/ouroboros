package org.hnau.bagent.ui.common

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.message.Message
import org.hnau.bagent.dto.plugin.tool.ToolCall
import org.hnau.bagent.dto.plugin.tool.ToolResponse
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.remotestate.common.RemoteFunction
import org.hnau.remotestate.common.RemoteState

@Serializable
@Fold
sealed interface TaskStateState {

    @Serializable
    @SerialName("active")
    data class Active(
        val archive: RemoteFunction<Unit, Unit>,
        val state: RemoteState<State>,
    ) : TaskStateState {

        @Serializable
        @Fold
        sealed interface State {

            @Serializable
            @SerialName("llm")
            data object LLM : State

            @Serializable
            @SerialName("tools")
            data class Tools(
                val tools: Map<Int, Tool>,
            ) : State {

                @Serializable
                data class Tool(
                    val call: ToolCall,
                    val state: RemoteState<State>,
                ) {

                    @Serializable
                    sealed interface State {

                        @Serializable
                        @SerialName("waiting_for_approve")
                        data class WaitingForApprove(
                            val approve: RemoteFunction<Unit, Unit>,
                            val decline: RemoteFunction<String, Unit>,
                        ) : State

                        @Serializable
                        @SerialName("executing")
                        data object Executing : State

                        @Serializable
                        @SerialName("done")
                        data class Done(
                            val response: ToolResponse,
                        ) : State
                    }
                }
            }


            @Serializable
            @SerialName("user")
            data class User(
                val addMessage: RemoteFunction<Message, Unit>,
            ) : State
        }
    }

    @Serializable
    @SerialName("archived")
    data class Archived(
        val unarchive: RemoteFunction<Unit, Unit>,
    ) : TaskStateState
}