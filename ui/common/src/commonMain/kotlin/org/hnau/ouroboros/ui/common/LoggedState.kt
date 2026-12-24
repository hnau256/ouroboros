package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable
import org.hnau.remotestate.common.RemoteState

@Serializable
data class LoggedState(
    val mainCircleState: RemoteState<MainCircleState>,
    val settings: SettingsState,
    val memory: MemoryState,
    val messages: MessagesState,
)
