package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable
import org.hnau.ouroboros.dto.memory.MemoryRecord
import org.hnau.ouroboros.dto.memory.MemoryRecordAge
import org.hnau.remotestate.common.RemoteMap

@Serializable
data class MemoryState(
    val records: RemoteMap<MemoryRecord, MemoryRecordAge>,
)
