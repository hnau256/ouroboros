package org.hnau.bagent.processor.memory

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.raise.either
import kotlinx.coroutines.flow.first
import org.hnau.bagent.db.settings.Setting
import org.hnau.bagent.db.settings.Settings
import org.hnau.bagent.dto.memory.MemoryRecordId
import org.hnau.bagent.dto.memory.MemoryState
import org.hnau.bagent.dto.memory.MemoryUpdate
import org.hnau.bagent.dto.memory.MemoryUpdateError
import org.hnau.bagent.dto.memory.applyUpdates
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.foldNullable

class Memory(
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val settings: Settings
    }

    private val setting: Setting<MemoryState>
        get() = dependencies.settings.memory

    suspend fun awaitStateWithNewRecords(): MemoryState = setting
        .value
        .first { state ->
            state.records.any { record ->
                state.readUpTo.foldNullable(
                    ifNull = { true },
                    ifNotNull = { readUpTo -> record.key.id > readUpTo.id }
                )
            }
        }

    suspend fun update(
        updates: List<MemoryUpdate>,
        readUpTo: MemoryRecordId?,
    ): Either<MemoryUpdateError, MemoryState> = setting.update { current ->

        val updatedOrError = either {

            val newRecords = current
                .records
                .applyUpdates(updates)
                .bind()

            current.copy(
                records = newRecords,
                readUpTo = readUpTo ?: current.readUpTo,
            )
        }

        val updatedOrCurrent = updatedOrError.getOrElse { current }
        updatedOrCurrent to updatedOrError
    }
}
