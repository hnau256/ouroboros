package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.dto.memory.MemoryRecord
import org.hnau.ouroboros.dto.memory.MemoryRecordAge
import org.hnau.remotestate.common.RemoteFunction
import org.hnau.remotestate.common.RemoteMap
import org.hnau.remotestate.common.RemoteState
import kotlin.time.Instant

@Serializable
data class LoggedState(
    val logout: RemoteFunction<Unit, Unit>,
    val mainCircleState: RemoteState<MainCircleState>,
    val settings: SettingsState,
    val memory: RemoteMap<MemoryRecord, MemoryRecordAge>,
    val unreadMessages: RemoteMap<Instant, MarkDown>,
    val sendMessage: RemoteFunction<String, Unit>,
)
