package org.hnau.ouroboros.processor.api.memory

import kotlinx.coroutines.flow.StateFlow

data class Memory(
    val records: StateFlow<List<MemoryRecord>>,
) {

    companion object
}