package org.hnau.ouroboros.processor.api.memory

import kotlinx.coroutines.flow.StateFlow

data class Memory(
    val records: StateFlow<MemoryRecordAgeValues<List<MemoryRecord>>>,
    val addNewRecord: suspend (record: MemoryRecord) -> Unit,
) {

    companion object
}
