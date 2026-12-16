package org.hnau.bagent.ui.common

import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.remotestate.common.RemoteFunction
import org.hnau.remotestate.common.RemoteState

@Serializable
data class SettingsState(
    val llmConnectionConfig: Item<LLMConnectionConfig?>,
) {

    @Serializable
    data class Item<T>(
        val current: RemoteState<T>,
        val update: RemoteFunction<T, Unit>,
    )
}