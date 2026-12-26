package org.hnau.ouroboros.processor.impl.memory

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Loadable
import org.hnau.commons.kotlin.Loading
import org.hnau.commons.kotlin.Ready
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.db.settings.Setting
import org.hnau.ouroboros.db.settings.Settings
import org.hnau.ouroboros.processor.api.memory.MemoryRecord
import org.hnau.ouroboros.processor.api.memory.MemoryRecordAge
import org.hnau.ouroboros.processor.api.memory.MemoryRecordAgeValues
import org.hnau.ouroboros.processor.api.memory.copy

class Memory internal constructor(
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

    internal fun awaitStateWithNewRecords(
        scope: CoroutineScope,
    ): Deferred<MemoryRecordAgeValues<List<MemoryRecord>>> = setting
        .value
        .value
        .takeIf { state -> state.new.isNotEmpty() }
        ?.let(::CompletableDeferred)
        ?: scope.async(start = CoroutineStart.UNDISPATCHED) {
            setting
                .value
                .first { state -> state.new.isNotEmpty() }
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

    internal suspend fun update(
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
