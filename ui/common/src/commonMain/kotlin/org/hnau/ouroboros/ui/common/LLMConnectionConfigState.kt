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
        val models: RemoteState<Loadable<LoadModelsResult>>,
        val setModelManual: RemoteFunction<ModelId, Unit>?,
    ) {

        @Serializable
        @Fold
        sealed interface LoadModelsResult {

            @Serializable
            @SerialName("error")
            data class Error(
                val message: String?,
                val retry: RemoteFunction<Unit, Unit>,
            ) : LoadModelsResult

            @Serializable
            @SerialName("success")
            data class Models(
                val models: List<Model>,
            ) : LoadModelsResult
        }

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
                ) : State
            }
        }
    }
}