package org.hnau.bagent.memory.impl

import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
import org.hnau.commons.kotlin.foldNullable
import java.sql.Connection
import kotlin.time.Instant

internal class DBMemoryStorage(
    private val owner: String,
    private val dbAccessor: DBAccessor,
    initialRecords: List<Timestamped<MarkDown>>,
    initialReadUpTo: Instant?,
) : MemoryStorage {

    private val mutex = Mutex()

    private val state: MutableStateFlow<Records> = MutableStateFlow(
        Records(
            records = initialRecords,
            readUpTo = initialReadUpTo,
        )
    )

    override suspend fun getRecordsWithNew(): MemoryRecordsWithNew {
        state.first { records -> records.hasNew() }
        return mutex.withLock {
            val snapshot = state.value
            MemoryRecordsWithNew(
                old = snapshot.oldRecords(),
                new = snapshot
                    .newRecords()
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
                records = state.value,
                operations = emptyList(),
            ),
        ) { applied, edit -> applied.apply(edit) }
        dbAccessor.withConnection { connection ->
            connection.inTransaction {
                applied.operations.forEach { operation -> operation() }
            }
            state.value = applied.records
        }
    }

    private class Applied(
        val records: Records,
        val operations: List<Connection.() -> Unit>,
    )

    private fun Applied.apply(
        edit: MemoryEdit,
    ): Applied = edit.fold(
        ifAdd = { content ->
            val record = Timestamped(
                timestamp = nextTimestamp(records.lastTimestamp),
                value = content,
            )
            Applied(
                records = records.add(record),
                operations = operations + { insertMemoryRecord(owner, record) },
            )
        },
        ifChange = { timestamp, content ->
            Applied(
                records = records.change(timestamp, content),
                operations = operations + { updateMemoryRecordContent(owner, timestamp, content) },
            )
        },
        ifDelete = { timestamp ->
            Applied(
                records = records.delete(timestamp),
                operations = operations + { deleteMemoryRecord(owner, timestamp) },
            )
        },
        ifAdvanceReadUpTo = { timestamp ->
            Applied(
                records = records.advanceReadUpTo(timestamp),
                operations = operations + { upsertMemoryReadUpTo(owner, timestamp) },
            )
        },
    )
}

private data class Records(
    val records: List<Timestamped<MarkDown>>,
    val readUpTo: Instant?,
) {

    val lastTimestamp: Instant?
        get() = records.lastOrNull()?.timestamp

    fun add(
        record: Timestamped<MarkDown>,
    ): Records = copy(records = records + record)

    fun change(
        timestamp: Instant,
        content: MarkDown,
    ): Records {
        requireExisting(timestamp)
        return copy(
            records = records.map { record ->
                (record.timestamp == timestamp).foldBoolean(
                    ifTrue = { record.copy(value = content) },
                    ifFalse = { record },
                )
            }
        )
    }

    fun delete(
        timestamp: Instant,
    ): Records {
        requireExisting(timestamp)
        return copy(
            records = records.filterNot { record -> record.timestamp == timestamp },
        )
    }

    fun advanceReadUpTo(
        timestamp: Instant,
    ): Records = copy(
        readUpTo = readUpTo.foldNullable(
            ifNull = { timestamp },
            ifNotNull = { current -> maxOf(current, timestamp) },
        )
    )

    fun hasNew(): Boolean = records.any(::isNew)

    fun oldRecords(): List<Timestamped<MarkDown>> = records.filterNot(::isNew)

    fun newRecords(): List<Timestamped<MarkDown>> = records.filter(::isNew)

    private fun isNew(
        record: Timestamped<MarkDown>,
    ): Boolean = readUpTo.foldNullable(
        ifNull = { true },
        ifNotNull = { readUpTo -> record.timestamp > readUpTo },
    )

    private fun requireExisting(
        timestamp: Instant,
    ) {
        records
            .any { record -> record.timestamp == timestamp }
            .foldBoolean(
                ifTrue = {},
                ifFalse = { error("Memory record $timestamp is not found") },
            )
    }
}
