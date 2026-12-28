package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable
import org.hnau.remotestate.common.RemoteState

@Serializable
data class AsyncsState(
    val active: RemoteState<List<AsyncState>>,
)
