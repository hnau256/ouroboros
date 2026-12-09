package org.hnau.bagent.dto.memory

import kotlinx.serialization.Serializable

@Serializable
data class MemoryState(
    val records: MemoryRecords = emptyList(),
    val readUpTo: MemoryRecordId? = null,
) {

    companion object {

        val Empty: MemoryState = MemoryState()
    }
}
