package org.hnau.bagent.ui.common

import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.MainCircleState
import org.hnau.remotestate.common.RemoteFunction
import org.hnau.remotestate.common.RemoteState

@Serializable
data class LoggedState(
    val logout: RemoteFunction<Unit, Unit>,
    val mainCircleState: RemoteState<MainCircleState>,
)
