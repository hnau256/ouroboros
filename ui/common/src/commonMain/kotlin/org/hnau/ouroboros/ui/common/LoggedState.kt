package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable
import org.hnau.remotestate.common.RemoteFunction
import org.hnau.remotestate.common.RemoteState

@Serializable
data class LoggedState(
    val logout: RemoteFunction<Unit, Unit>,
    val mainCircleState: RemoteState<MainCircleState>,
    val settings: SettingsState,
    val sendMessage: RemoteFunction<String, Unit>,
)
