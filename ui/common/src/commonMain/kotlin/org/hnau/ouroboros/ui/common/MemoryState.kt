package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable
import org.hnau.ouroboros.processor.api.memory.MemoryRecord
import org.hnau.ouroboros.processor.api.memory.MemoryRecordAge
import org.hnau.remotestate.common.RemoteMap

@Serializable
data class MemoryState(
    val records: RemoteMap<MemoryRecord, MemoryRecordAge>,
)
