package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable
import org.hnau.ouroboros.processor.api.user.UserPrompt
import org.hnau.remotestate.common.RemoteFunction

@Serializable
data class SettingsState(
    val llmConnectionConfig: LLMConnectionConfigState,
    val mainCircleUserPrompt: MutableRemoteState<UserPrompt?>,
    val logout: RemoteFunction<Unit, Unit>,
)
