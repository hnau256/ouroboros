package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable
import org.hnau.remotestate.common.RemoteMap
import org.hnau.remotestate.common.RemoteState
import kotlin.time.Instant

@Serializable
data class LoggedState(
    val mainCircleState: RemoteState<MainCircleState>,
    val settings: SettingsState,
    val memory: MemoryState,
    val messages: MessagesState,
    val asyncs: AsyncsState,
    val attentions: RemoteMap<Instant, AttentionState>,
)
