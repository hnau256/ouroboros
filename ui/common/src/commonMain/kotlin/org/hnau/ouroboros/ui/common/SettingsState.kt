package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable

@Serializable
data class SettingsState(
    val llmConnectionConfig: LLMConnectionConfigState,
)

