package org.hnau.ouroboros.ui.common

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.Loadable
import org.hnau.ouroboros.dto.llm.LLMProviderConnectionConfig
import org.hnau.ouroboros.dto.llm.ModelId
import org.hnau.remotestate.common.RemoteFunction
import org.hnau.remotestate.common.RemoteState

@Serializable
data class LLMConnectionConfigState(
    val connection: RemoteState<Connection?>,
    val setConnection: RemoteFunction<LLMProviderConnectionConfig, Unit>,
) {

    @Serializable
    data class Connection(
        val config: LLMProviderConnectionConfig,
        val models: RemoteState<Loadable<List<Model>?>>,
    ) {

        @Serializable
        data class Model(
            val id: ModelId,
            val state: RemoteState<State>,
        ) {

            @Serializable
            @Fold
            sealed interface State {

                @Serializable
                @SerialName("selected")
                data object Selected : State

                @Serializable
                @SerialName("not_selected")
                data class NotSelected(
                    val select: RemoteFunction<Unit, Unit>,
                ): State
            }
        }
    }
}