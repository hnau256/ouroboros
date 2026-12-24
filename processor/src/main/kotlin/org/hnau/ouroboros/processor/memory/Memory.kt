package org.hnau.ouroboros.processor.memory

import kotlinx.coroutines.flow.first
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.db.settings.Setting
import org.hnau.ouroboros.db.settings.Settings
import org.hnau.ouroboros.dto.memory.MemoryRecord
import org.hnau.ouroboros.dto.memory.MemoryRecordAge
import org.hnau.ouroboros.dto.memory.MemoryRecordAgeValues
import org.hnau.ouroboros.dto.memory.copy

class Memory(
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val settings: Settings
    }

    private val setting: Setting<MemoryRecordAgeValues<List<MemoryRecord>>>
        get() = dependencies.settings.memory

    fun getStateWithNewRecordsOrNull(): MemoryRecordAgeValues<List<MemoryRecord>>? =
        setting
            .value
            .value
            .takeIf { state ->
                state.new.isNotEmpty()
            }

    suspend fun awaitStateWithNewRecords(): MemoryRecordAgeValues<List<MemoryRecord>> =
        setting
            .value
            .first { state ->
                state.new.isNotEmpty()
            }

    suspend fun addNewRecord(
        record: MemoryRecord,
    ) {
        setting.update { current ->
            val newState = current.copy(
                memoryRecordAge = MemoryRecordAge.New,
            ) { newRecords ->
                newRecords + record
            }
            newState to Unit
        }
    }

    suspend fun update(
        recordsToRemove: List<MemoryRecord>,
        recordsToAddAsOld: List<MemoryRecord>,
    ) {
        setting.update { current ->
            val state = current.map { records ->
                records.filter { it !in recordsToRemove }
            }.copy(
                memoryRecordAge = MemoryRecordAge.Old,
            ) { oldRecords ->
                oldRecords + recordsToAddAsOld
            }
            state to Unit
        }
    }
}
