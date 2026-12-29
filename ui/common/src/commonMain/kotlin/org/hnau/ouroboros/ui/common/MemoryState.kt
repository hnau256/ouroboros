package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable
import org.hnau.ouroboros.processor.api.memory.MemoryRecord
import org.hnau.remotestate.common.RemoteState

@Serializable
data class MemoryState(
    val records: RemoteState<List<MemoryRecord>>,
)