package org.hnau.ouroboros.processor.memory

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Loadable
import org.hnau.commons.kotlin.Loading
import org.hnau.commons.kotlin.Ready
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.db.settings.Setting
import org.hnau.ouroboros.db.settings.Settings
import org.hnau.ouroboros.dto.memory.MemoryRecord
import org.hnau.ouroboros.dto.memory.MemoryRecordAge
import org.hnau.ouroboros.dto.memory.MemoryRecordAgeValues
import org.hnau.ouroboros.dto.memory.copy

class Memory(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val settings: Settings
    }

    private val setting: Setting<MemoryRecordAgeValues<List<MemoryRecord>>>
        get() = dependencies.settings.memory

    val records: StateFlow<MemoryRecordAgeValues<List<MemoryRecord>>>
        get() = setting.value

    val recordsWithNewOrLoading: StateFlow<Loadable<MemoryRecordAgeValues<List<MemoryRecord>>>> =
        setting
            .value
            .mapState(scope) { state ->
                state
                    .takeIf { it.new.isNotEmpty() }
                    .foldNullable(
                        ifNull = { Loading },
                        ifNotNull = ::Ready,
                    )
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
