package org.hnau.bagent.processor.memory

import kotlinx.coroutines.flow.first
import org.hnau.bagent.db.settings.Setting
import org.hnau.bagent.db.settings.Settings
import org.hnau.bagent.dto.memory.MemoryRecord
import org.hnau.bagent.dto.memory.MemoryRecordAge
import org.hnau.bagent.dto.memory.MemoryRecordAgeValues
import org.hnau.bagent.dto.memory.copy
import org.hnau.commons.gen.pipe.annotations.Pipe

class Memory(
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val settings: Settings
    }

    private val setting: Setting<MemoryRecordAgeValues<List<MemoryRecord>>>
        get() = dependencies.settings.memory

    suspend fun awaitStateWithNewRecords(): MemoryRecordAgeValues<List<MemoryRecord>> = setting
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

    suspend fun updateOldAndMoveNewToOld(
        newOld: List<MemoryRecord>,
    ) {
        setting.update { current ->
            val state = MemoryRecordAgeValues(
                old = newOld + current.new,
                new = emptyList(),
            )
            state to Unit
        }
    }
}
