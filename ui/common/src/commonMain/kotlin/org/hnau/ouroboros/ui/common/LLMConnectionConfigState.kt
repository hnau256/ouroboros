package org.hnau.ouroboros.ui.common

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.Loadable
import org.hnau.ouroboros.dto.llm.LLMProviderConfig
import org.hnau.ouroboros.dto.llm.ModelId
import org.hnau.remotestate.common.RemoteFunction
import org.hnau.remotestate.common.RemoteState

@Serializable
data class LLMConnectionConfigState(
    val connection: RemoteState<Connection?>,
    val setProvider: RemoteFunction<LLMProviderConfig, Unit>,
) {

    @Serializable
    data class Connection(
        val provider: LLMProviderConfig,
        val models: RemoteState<Loadable<Models>>,
        val selectedModel: RemoteState<ModelId?>,
        val setModel: RemoteFunction<ModelId, Unit>,
    ) {

        @Serializable
        @Fold
        sealed interface Models {

            @Serializable
            @SerialName("error")
            data class Error(
                val message: String?,
                val retry: RemoteFunction<Unit, Unit>,
            ) : Models

            @Serializable
            @SerialName("success")
            data class Success(
                val models: List<ModelId>,
            ) : Models
        }
    }
}