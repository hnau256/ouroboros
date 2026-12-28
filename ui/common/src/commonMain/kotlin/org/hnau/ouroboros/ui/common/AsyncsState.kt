package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable
import org.hnau.ouroboros.processor.api.async.AsyncLaunchId
import org.hnau.remotestate.common.RemoteMap

@Serializable
data class AsyncsState(
    val active: RemoteMap<AsyncLaunchId, AsyncState>,
)
