package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable
import org.hnau.remotestate.common.RemoteFunction
import org.hnau.remotestate.common.RemoteState

@Serializable
data class MutableRemoteState<T>(
    val current: RemoteState<T>,
    val update: RemoteFunction<T, Unit>,
)