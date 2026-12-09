package org.hnau.bagent.dialog.impl

import arrow.core.Either
import arrow.core.NonEmptyList
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.toNonEmptyListOrNull
import org.hnau.bagent.dialog.api.CircleStrings
import org.hnau.bagent.dialog.api.DeferredChanges
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.time.Timestamped
import org.hnau.bagent.memory.api.MemoryEdit
import org.hnau.bagent.memory.api.MemoryRecordsWithNew
import org.hnau.bagent.memory.api.MemoryStorage
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.foldNullable
import kotlin.time.Instant

@Fold
sealed interface CircleMemoryError {

    data class RecordNotFound(
        val index: Int,
    ) : CircleMemoryError

    data class RecordAlreadyDeleted(
        val index: Int,
    ) : CircleMemoryError
}

@Fold
sealed interface MemoryEntryOrigin {

    data class Persisted(
        val timestamp: Instant,
    ) : MemoryEntryOrigin

    data object Added : MemoryEntryOrigin
}

data class MemoryEntry(
    val index: Int,
    val content: MarkDown,
    val origin: MemoryEntryOrigin,
)

private data class ChangedMemoryEntry(
    val index: Int,
    val timestamp: Instant,
    val content: MarkDown,
)

private data class MemoryDiff(
    val added: List<MemoryEntry>,
    val changed: List<ChangedMemoryEntry>,
    val deleted: List<IndexedValue<Timestamped<MarkDown>>>,
) {

    val hasChanges: Boolean
        get() = added.isNotEmpty() || changed.isNotEmpty() || deleted.isNotEmpty()
}

internal data class CircleSnapshot(
    val all: List<IndexedValue<Timestamped<MarkDown>>>,
    val old: List<IndexedValue<Timestamped<MarkDown>>>,
    val new: NonEmptyList<IndexedValue<Timestamped<MarkDown>>>,
    val timestampByIndex: Map<Int, Instant>,
    val indexByTimestamp: Map<Instant, Int>,
) {

    companion object {

        fun from(
            records: MemoryRecordsWithNew,
        ): CircleSnapshot {
            val all = (records.old + records.new).sortedBy { record -> record.timestamp }

            val indexByTimestamp = all
                .mapIndexed { position, record -> record.timestamp to position + 1 }
                .toMap()

            val old = records.old
                .map { record -> record.withIndex(indexByTimestamp) }
                .sortedBy { record -> record.index }

            val new = records.new
                .map { record -> record.withIndex(indexByTimestamp) }
                .toList()
                .sortedBy { record -> record.index }
                .toNonEmptyListOrNull()
                ?: error("New memory records are expected to be non-empty")

            val timestampByIndex = indexByTimestamp
                .entries
                .associate { (timestamp, index) -> index to timestamp }

            return CircleSnapshot(
                all = all.map { record -> record.withIndex(indexByTimestamp) },
                old = old,
                new = new,
                timestampByIndex = timestampByIndex,
                indexByTimestamp = indexByTimestamp,
            )
        }
    }
}

internal data class CircleMemory(
    val snapshot: CircleSnapshot,
    val entries: List<MemoryEntry>,
    val nextIndex: Int,
    val revision: Int,
) {

    companion object {

        fun from(
            records: MemoryRecordsWithNew,
        ): CircleMemory {
            val snapshot = CircleSnapshot.from(records)
            return CircleMemory(
                snapshot = snapshot,
                entries = snapshot.all.map { record ->
                    MemoryEntry(
                        index = record.index,
                        content = record.value.value,
                        origin = MemoryEntryOrigin.Persisted(record.value.timestamp),
                    )
                },
                nextIndex = snapshot.all.size + 1,
                revision = 0,
            )
        }
    }

    val old: List<IndexedValue<Timestamped<MarkDown>>>
        get() = snapshot.old

    val new: NonEmptyList<IndexedValue<Timestamped<MarkDown>>>
        get() = snapshot.new

    fun add(
        content: MarkDown,
    ): Pair<CircleMemory, Int> {
        val index = nextIndex
        return copy(
            entries = entries + MemoryEntry(
                index = index,
                content = content,
                origin = MemoryEntryOrigin.Added,
            ),
            nextIndex = nextIndex + 1,
            revision = revision + 1,
        ) to index
    }

    fun replace(
        index: Int,
        content: MarkDown,
    ): Either<CircleMemoryError, CircleMemory> = either {
        ensure(entries.any { entry -> entry.index == index }) { missingIndexError(index) }
        copy(
            entries = entries.map { entry ->
                (entry.index == index).foldBoolean(
                    ifTrue = { entry.copy(content = content) },
                    ifFalse = { entry },
                )
            },
            revision = revision + 1,
        )
    }

    fun delete(
        index: Int,
    ): Either<CircleMemoryError, CircleMemory> = either {
        ensure(entries.any { entry -> entry.index == index }) { missingIndexError(index) }
        copy(
            entries = entries.filterNot { entry -> entry.index == index },
            revision = revision + 1,
        )
    }

    fun hasPendingChanges(): Boolean = diff().hasChanges

    fun buildEdits(): List<MemoryEdit> {
        val diff = diff()
        return buildList {
            add(MemoryEdit.AdvanceReadUpTo(snapshot.new.maxOf { record -> record.value.timestamp }))
            diff.deleted.forEach { record -> add(MemoryEdit.Delete(record.value.timestamp)) }
            diff.changed.forEach { record -> add(MemoryEdit.Change(record.timestamp, record.content)) }
            diff.added.forEach { record -> add(MemoryEdit.Add(record.content)) }
        }
    }

    fun summary(
        strings: CircleStrings,
    ): MarkDown {
        val diff = diff()
        return MarkDown(
            buildString {
                appendLine(strings.memory.review.header.text)
                diff.deleted.isNotEmpty().foldBoolean(
                    ifTrue = {
                        appendLine(strings.memory.review.deletedHeader.text)
                        diff.deleted.forEach { record ->
                            appendLine(strings.memory.review.deletedItem(record.index).text)
                        }
                    },
                    ifFalse = {},
                )
                diff.added.isNotEmpty().foldBoolean(
                    ifTrue = {
                        appendLine(strings.memory.review.addedHeader.text)
                        diff.added.forEach { record ->
                            appendLine(strings.memory.review.addedItem(record.index, record.content).text)
                        }
                    },
                    ifFalse = {},
                )
                diff.changed.isNotEmpty().foldBoolean(
                    ifTrue = {
                        appendLine(strings.memory.review.changedHeader.text)
                        diff.changed.forEach { record ->
                            appendLine(strings.memory.review.changedItem(record.index, record.content).text)
                        }
                    },
                    ifFalse = {},
                )
                appendLine(strings.memory.review.newRecordsWillBeMarkedRead.text)
                append(strings.finish.callAgain.text)
            }
        )
    }

    private fun missingIndexError(
        index: Int,
    ): CircleMemoryError = (index > 0 && index < nextIndex).foldBoolean(
        ifTrue = { CircleMemoryError.RecordAlreadyDeleted(index) },
        ifFalse = { CircleMemoryError.RecordNotFound(index) },
    )

    private fun diff(): MemoryDiff {
        val snapshotContentByTimestamp = snapshot.all.associate { record ->
            record.value.timestamp to record.value.value
        }

        val currentPersisted: Map<Instant, MarkDown> = entries.mapNotNull { entry ->
            entry.origin.fold<Pair<Instant, MarkDown>?>(
                ifPersisted = { timestamp -> timestamp to entry.content },
                ifAdded = { null },
            )
        }.toMap()

        val deleted = snapshot.all.filter { record ->
            record.value.timestamp !in currentPersisted
        }

        val changed: List<ChangedMemoryEntry> = entries.mapNotNull { entry ->
            entry.origin.fold<ChangedMemoryEntry?>(
                ifPersisted = { timestamp ->
                    (snapshotContentByTimestamp[timestamp] != entry.content).foldBoolean(
                        ifTrue = { ChangedMemoryEntry(entry.index, timestamp, entry.content) },
                        ifFalse = { null },
                    )
                },
                ifAdded = { null },
            )
        }

        val added = entries.filter { entry ->
            entry.origin.fold<Boolean>(
                ifPersisted = { false },
                ifAdded = { true },
            )
        }

        return MemoryDiff(
            added = added,
            changed = changed,
            deleted = deleted,
        )
    }
}

internal class CircleMemoryHolder(
    initial: CircleMemory,
) {

    var value: CircleMemory = initial
        private set

    fun add(
        content: MarkDown,
    ): Int {
        val (next, index) = value.add(content)
        value = next
        return index
    }

    fun replace(
        index: Int,
        content: MarkDown,
    ): Either<CircleMemoryError, Unit> = value
        .replace(index, content)
        .map { next -> value = next }

    fun delete(
        index: Int,
    ): Either<CircleMemoryError, Unit> = value
        .delete(index)
        .map { next -> value = next }
}

internal class CircleMemoryDeferredChanges(
    private val memory: CircleMemoryHolder,
    private val storage: MemoryStorage,
    private val strings: CircleStrings,
) : DeferredChanges {

    private var reviewedRevision: Int? = null

    override fun getNotReviewedUpdates(): MarkDown? {
        val current = memory.value
        if (!current.hasPendingChanges()) {
            return null
        }
        if (reviewedRevision == current.revision) {
            return null
        }
        reviewedRevision = current.revision
        return current.summary(strings)
    }

    override suspend fun applyUpdates() {
        memory.value
            .buildEdits()
            .toNonEmptyListOrNull()
            .foldNullable(
                ifNull = {},
                ifNotNull = { edits -> storage.edit(edits) },
            )
    }
}

private fun Timestamped<MarkDown>.withIndex(
    indexByTimestamp: Map<Instant, Int>,
): IndexedValue<Timestamped<MarkDown>> = IndexedValue(
    index = indexByTimestamp.getValue(timestamp),
    value = this,
)
