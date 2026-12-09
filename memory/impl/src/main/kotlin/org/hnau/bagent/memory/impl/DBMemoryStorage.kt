package org.hnau.bagent.memory.impl

import arrow.core.None
import arrow.core.NonEmptyList
import arrow.core.Option
import arrow.core.Some
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.hnau.bagent.db.settings.Setting
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.db.utils.inTransaction
import org.hnau.bagent.db.utils.nextTimestamp
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.time.Timestamped
import org.hnau.bagent.memory.api.MemoryEdit
import org.hnau.bagent.memory.api.MemoryRecordsWithNew
import org.hnau.bagent.memory.api.MemoryStorage
import org.hnau.bagent.memory.api.fold
import org.hnau.commons.kotlin.foldBoolean
import java.sql.Connection
import kotlin.time.Instant

internal class DBMemoryStorage(
    private val owner: String,
    private val dbAccessor: DBAccessor,
    initialRecords: List<Timestamped<MarkDown>>,
    private val readUpTo: Setting<Option<Instant>, Instant>,
) : MemoryStorage {

    private val mutex = Mutex()

    private val records: MutableStateFlow<List<Timestamped<MarkDown>>> =
        MutableStateFlow(initialRecords)

    override suspend fun getRecordsWithNew(): MemoryRecordsWithNew {
        combine(records, readUpTo.value) { records, readUpTo -> records to readUpTo }
            .first { (records, readUpTo) -> records.any { record -> record.isNew(readUpTo) } }
        return mutex.withLock {
            val snapshot = records.value
            val readUpToValue = readUpTo.value.value
            MemoryRecordsWithNew(
                old = snapshot.filterNot { record -> record.isNew(readUpToValue) },
                new = snapshot
                    .filter { record -> record.isNew(readUpToValue) }
                    .toNonEmptyListOrNull()
                    ?: error("New memory records are expected to be non-empty"),
            )
        }
    }

    override suspend fun edit(
        edits: NonEmptyList<MemoryEdit>,
    ) {
        mutex.withLock {
            editLocked(edits)
        }
    }

    private suspend fun editLocked(
        edits: NonEmptyList<MemoryEdit>,
    ) {
        val applied = edits.fold(
            Applied(
                records = records.value,
                operations = emptyList(),
                advanceReadUpTo = None,
            ),
        ) { applied, edit -> applied.apply(edit) }
        dbAccessor.withConnection { connection ->
            connection.inTransaction {
                applied.operations.forEach { operation -> operation() }
            }
            records.value = applied.records
        }
        applied
            .advanceReadUpTo
            .onSome { timestamp ->
                readUpTo.access { current ->
                    current.fold(
                        ifEmpty = { timestamp },
                        ifSome = { existing -> maxOf(existing, timestamp) },
                    ) to Unit
                }
            }
    }

    private data class Applied(
        val records: List<Timestamped<MarkDown>>,
        val operations: List<Connection.() -> Unit>,
        val advanceReadUpTo: Option<Instant>,
    )

    private fun Applied.apply(
        edit: MemoryEdit,
    ): Applied = edit.fold(
        ifAdd = { content ->
            val record = Timestamped(
                timestamp = nextTimestamp(records.lastTimestamp),
                value = content,
            )
            copy(
                records = records + record,
                operations = operations + { insertMemoryRecord(owner, record) },
            )
        },
        ifChange = { timestamp, content ->
            copy(
                records = records.change(timestamp, content),
                operations = operations + { updateMemoryRecordContent(owner, timestamp, content) },
            )
        },
        ifDelete = { timestamp ->
            copy(
                records = records.delete(timestamp),
                operations = operations + { deleteMemoryRecord(owner, timestamp) },
            )
        },
        ifAdvanceReadUpTo = { timestamp ->
            copy(
                advanceReadUpTo = advanceReadUpTo.fold(
                    ifEmpty = { Some(timestamp) },
                    ifSome = { current -> Some(maxOf(current, timestamp)) },
                ),
            )
        },
    )
}

private val List<Timestamped<MarkDown>>.lastTimestamp: Instant?
    get() = lastOrNull()?.timestamp

private fun Timestamped<MarkDown>.isNew(
    readUpTo: Option<Instant>,
): Boolean = readUpTo.fold(
    ifEmpty = { true },
    ifSome = { readUpTo -> timestamp > readUpTo },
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
