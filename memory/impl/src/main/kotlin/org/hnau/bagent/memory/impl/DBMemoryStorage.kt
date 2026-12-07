package org.hnau.bagent.memory.impl

import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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
    initialOld: List<Timestamped<MarkDown>>,
    initialNew: List<Timestamped<MarkDown>>,
) : MemoryStorage {

    private val mutex = Mutex()

    private val records: MutableStateFlow<Records> = MutableStateFlow(
        Records(
            old = initialOld,
            new = initialNew,
        )
    )

    override suspend fun getRecordsWithNew(): MemoryRecordsWithNew = records
        .mapNotNull { records ->
            records
                .new
                .toNonEmptyListOrNull()
                .foldNullable(
                    ifNull = { null },
                    ifNotNull = { new ->
                        MemoryRecordsWithNew(
                            old = records.old,
                            new = new,
                        )
                    },
                )
        }
        .first()

    override suspend fun edit(
        edits: NonEmptyList<MemoryEdit>,
    ) {
        withContext(NonCancellable) {
            mutex.withLock {
                val applied = edits.fold(
                    Applied(
                        records = records.value,
                        operations = emptyList(),
                    ),
                ) { applied, edit -> applied.apply(edit) }
                dbAccessor.withConnection { connection ->
                    connection.inTransaction {
                        applied.operations.forEach { operation -> operation() }
                    }
                }
                records.value = applied.records
            }
        }
    }

    private class Applied(
        val records: Records,
        val operations: List<Connection.() -> Unit>,
    )

    private fun Applied.apply(
        edit: MemoryEdit,
    ): Applied = edit.fold(
        ifAdd = { content, freshness ->
            val record = Timestamped(
                timestamp = nextTimestamp(records.lastTimestamp),
                value = content,
            )
            Applied(
                records = records.add(record, freshness),
                operations = operations + { insertMemoryRecord(owner, record, freshness) },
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
        ifMarkOld = { timestamp ->
            Applied(
                records = records.markOld(timestamp),
                operations = operations + { markMemoryRecordOld(owner, timestamp) },
            )
        },
    )
}

private data class Records(
    val old: List<Timestamped<MarkDown>>,
    val new: List<Timestamped<MarkDown>>,
) {

    val lastTimestamp: Instant?
        get() = listOfNotNull(old.lastOrNull(), new.lastOrNull()).maxOfOrNull(Timestamped<MarkDown>::timestamp)

    fun add(
        record: Timestamped<MarkDown>,
        freshness: MemoryEdit.Freshness,
    ): Records = freshness.fold(
        ifNew = { copy(new = new + record) },
        ifOld = { copy(old = old + record) },
    )

    fun change(
        timestamp: Instant,
        content: MarkDown,
    ): Records {
        requireExisting(timestamp)
        val change = { record: Timestamped<MarkDown> ->
            (record.timestamp == timestamp).foldBoolean(
                ifTrue = { record.copy(value = content) },
                ifFalse = { record },
            )
        }
        return Records(
            old = old.map(change),
            new = new.map(change),
        )
    }

    fun delete(
        timestamp: Instant,
    ): Records {
        requireExisting(timestamp)
        return Records(
            old = old.filterNot { record -> record.timestamp == timestamp },
            new = new.filterNot { record -> record.timestamp == timestamp },
        )
    }

    fun markOld(
        timestamp: Instant,
    ): Records = new
        .find { record -> record.timestamp == timestamp }
        .foldNullable(
            ifNull = { error("New memory record $timestamp is not found") },
            ifNotNull = { record ->
                Records(
                    old = (old + record).sortedBy(Timestamped<MarkDown>::timestamp),
                    new = new - record,
                )
            },
        )

    private fun requireExisting(
        timestamp: Instant,
    ) {
        (old + new)
            .any { record -> record.timestamp == timestamp }
            .foldBoolean(
                ifTrue = {},
                ifFalse = { error("Memory record $timestamp is not found") },
            )
    }
}
