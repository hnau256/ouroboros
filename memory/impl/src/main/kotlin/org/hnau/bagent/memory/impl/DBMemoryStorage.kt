package org.hnau.bagent.memory.impl

import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.flow.first
import org.hnau.bagent.db.settings.Setting
import org.hnau.bagent.db.utils.nextTimestamp
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.MemoryState
import org.hnau.bagent.dto.time.Timestamped
import org.hnau.bagent.memory.api.MemoryEdit
import org.hnau.bagent.memory.api.MemoryRecordsWithNew
import org.hnau.bagent.memory.api.MemoryStorage
import org.hnau.bagent.memory.api.fold
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.foldNullable
import kotlin.time.Instant

internal class DBMemoryStorage(
    private val state: Setting<MemoryState>,
) : MemoryStorage {

    override suspend fun getRecordsWithNew(): MemoryRecordsWithNew {
        val current = state.value.first { state ->
            state.records.any { record -> record.isNew(state.readUpTo) }
        }
        return MemoryRecordsWithNew(
            old = current.records.filterNot { record -> record.isNew(current.readUpTo) },
            new = current.records
                .filter { record -> record.isNew(current.readUpTo) }
                .toNonEmptyListOrNull()
                ?: error("New memory records are expected to be non-empty"),
        )
    }

    override suspend fun edit(
        edits: NonEmptyList<MemoryEdit>,
    ) {
        state.update { current ->
            val updated = edits.fold(current) { acc, edit -> acc.apply(edit) }
            updated to Unit
        }
    }
}

private fun MemoryState.apply(
    edit: MemoryEdit,
): MemoryState = edit.fold(
    ifAdd = { content ->
        val record = Timestamped(
            timestamp = nextTimestamp(records.lastTimestamp),
            value = content,
        )
        copy(records = records + record)
    },
    ifChange = { timestamp, content ->
        copy(records = records.change(timestamp, content))
    },
    ifDelete = { timestamp ->
        copy(records = records.delete(timestamp))
    },
    ifAdvanceReadUpTo = { timestamp ->
        copy(
            readUpTo = readUpTo.foldNullable(
                ifNull = { timestamp },
                ifNotNull = { current -> maxOf(current, timestamp) },
            ),
        )
    },
)

private val List<Timestamped<MarkDown>>.lastTimestamp: Instant?
    get() = lastOrNull()?.timestamp

private fun Timestamped<MarkDown>.isNew(
    readUpTo: Instant?,
): Boolean = readUpTo.foldNullable(
    ifNull = { true },
    ifNotNull = { readUpTo -> timestamp > readUpTo },
)

private fun List<Timestamped<MarkDown>>.change(
    timestamp: Instant,
    content: MarkDown,
): List<Timestamped<MarkDown>> {
    requireExisting(timestamp)
    return map { record ->
        (record.timestamp == timestamp).foldBoolean(
            ifTrue = { record.copy(value = content) },
            ifFalse = { record },
        )
    }
}

private fun List<Timestamped<MarkDown>>.delete(
    timestamp: Instant,
): List<Timestamped<MarkDown>> {
    requireExisting(timestamp)
    return filterNot { record -> record.timestamp == timestamp }
}

private fun List<Timestamped<MarkDown>>.requireExisting(
    timestamp: Instant,
) {
    any { record -> record.timestamp == timestamp }.foldBoolean(
        ifTrue = {},
        ifFalse = { error("Memory record $timestamp is not found") },
    )
}
