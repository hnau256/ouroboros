package org.hnau.bagent.ui.common

import kotlinx.serialization.Serializable
import org.hnau.remotestate.common.RemoteFunction

@Serializable
data class LoggedState(
    val logout: RemoteFunction<Unit, Unit>,
    val tasks: TasksState,
)
