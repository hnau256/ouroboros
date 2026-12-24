package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable
import org.hnau.remotestate.common.RemoteFunction

@Serializable
data class SettingsState(
    val llmConnectionConfig: LLMConnectionConfigState,
    val logout: RemoteFunction<Unit, Unit>,
)
