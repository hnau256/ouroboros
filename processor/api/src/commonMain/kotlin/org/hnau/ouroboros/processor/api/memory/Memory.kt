package org.hnau.ouroboros.processor.api.memory

import kotlinx.coroutines.flow.StateFlow

data class Memory(
    val records: StateFlow<Map<MemoryRecordId, MemoryRecord>>,
) {

    companion object
}
