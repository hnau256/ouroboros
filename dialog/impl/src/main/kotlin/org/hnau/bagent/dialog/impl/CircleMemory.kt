package org.hnau.bagent.dialog.impl

import arrow.core.Either
import arrow.core.NonEmptyList
import arrow.core.left
import arrow.core.right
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
sealed interface MemoryUpdate {

    data class Add(
        val index: Int,
        val content: MarkDown,
    ) : MemoryUpdate

    data class Replace(
        val index: Int,
        val content: MarkDown,
    ) : MemoryUpdate

    data class Delete(
        val index: Int,
    ) : MemoryUpdate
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
                .sortedBy({ record: IndexedValue<Timestamped<MarkDown>> -> record.index })

            val new = records.new
                .map { record -> record.withIndex(indexByTimestamp) }
                .toList()
                .sortedBy({ record: IndexedValue<Timestamped<MarkDown>> -> record.index })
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

/**
 * Immutable memory of one circle.
 *
 * The only evolving part is [updates]: an append-only list of operations.
 * All derived state (pending additions/replacements/deletions, edits to commit,
 * summary, next index) is computed from [updates].
 */
internal data class CircleMemory(
    val snapshot: CircleSnapshot,
    val updates: List<MemoryUpdate> = emptyList(),
) {

    companion object {

        fun from(
            records: MemoryRecordsWithNew,
        ): CircleMemory = CircleMemory(
            snapshot = CircleSnapshot.from(records),
        )
    }

    val old: List<IndexedValue<Timestamped<MarkDown>>>
        get() = snapshot.old

    val new: NonEmptyList<IndexedValue<Timestamped<MarkDown>>>
        get() = snapshot.new

    private val nextIndex: Int
        get() = snapshot.all.size + updates.count { update -> update.isAdd() } + 1

    fun add(
        content: MarkDown,
    ): Pair<CircleMemory, Int> {
        val index = nextIndex
        return copy(updates = updates + MemoryUpdate.Add(index, content)) to index
    }

    fun replace(
        index: Int,
        content: MarkDown,
    ): Either<CircleMemoryError, CircleMemory> {
        if (!indexExists(index)) {
            return CircleMemoryError.RecordNotFound(index).left()
        }
        if (indexIsDeleted(index)) {
            return CircleMemoryError.RecordAlreadyDeleted(index).left()
        }
        return copy(updates = updates + MemoryUpdate.Replace(index, content)).right()
    }

    fun delete(
        index: Int,
    ): Either<CircleMemoryError, CircleMemory> {
        if (!indexExists(index)) {
            return CircleMemoryError.RecordNotFound(index).left()
        }
        if (indexIsDeleted(index)) {
            return CircleMemoryError.RecordAlreadyDeleted(index).left()
        }
        return copy(updates = updates + MemoryUpdate.Delete(index)).right()
    }

    fun hasPendingChanges(): Boolean = foldUpdates().hasChanges

    fun buildEdits(): List<MemoryEdit> {
        val state = foldUpdates()
        return buildList {
            new.forEach { record ->
                if (record.value.timestamp !in state.deleted) {
                    add(MemoryEdit.MarkOld(record.value.timestamp))
                }
            }
            state.deleted.forEach { timestamp ->
                add(MemoryEdit.Delete(timestamp))
            }
            state.changed.forEach { (timestamp, content) ->
                add(MemoryEdit.Change(timestamp, content))
            }
            state.added.forEach { (_, content) ->
                add(MemoryEdit.Add(content, MemoryEdit.Freshness.New))
            }
        }
    }

    fun summary(
        strings: CircleStrings,
    ): MarkDown {
        val state = foldUpdates()
        return MarkDown(
            buildString {
                appendLine(strings.memory.review.header.text)
                state.added.forEach { (index, content) ->
                    appendLine(strings.memory.review.add(index, content).text)
                }
                state.changed.forEach { (timestamp, content) ->
                    appendLine(strings.memory.review.replace(snapshot.indexByTimestamp.getValue(timestamp), content).text)
                }
                state.deleted.forEach { timestamp ->
                    appendLine(strings.memory.review.delete(snapshot.indexByTimestamp.getValue(timestamp)).text)
                }
                appendLine(strings.memory.review.newRecordsWillBeMarkedRead.text)
                append(strings.finish.callAgain.text)
            }
        )
    }

    private fun indexExists(
        index: Int,
    ): Boolean = index in snapshot.timestampByIndex ||
        updates.any { update -> update.isAdd(index) }

    private fun indexIsDeleted(
        index: Int,
    ): Boolean = updates.any { update -> update.isDelete(index) }

    private fun foldUpdates(): UpdatesState {
        val added = linkedMapOf<Int, MarkDown>()
        val changed = linkedMapOf<Instant, MarkDown>()
        val deleted = linkedSetOf<Instant>()

        updates.forEach { update ->
            update.fold(
                ifAdd = { index, content ->
                    added[index] = content
                },
                ifReplace = { index, content ->
                    (index in added).foldBoolean(
                        ifTrue = { added[index] = content },
                        ifFalse = {
                            snapshot.timestampByIndex[index].foldNullable(
                                ifNull = {},
                                ifNotNull = { timestamp -> changed[timestamp] = content },
                            )
                        },
                    )
                },
                ifDelete = { index ->
                    added.remove(index).foldNullable(
                        ifNull = {
                            snapshot.timestampByIndex[index].foldNullable(
                                ifNull = {},
                                ifNotNull = { timestamp ->
                                    deleted += timestamp
                                    changed.remove(timestamp)
                                },
                            )
                        },
                        ifNotNull = {},
                    )
                },
            )
        }

        return UpdatesState(
            added = added,
            changed = changed,
            deleted = deleted,
        )
    }

    private data class UpdatesState(
        val added: Map<Int, MarkDown>,
        val changed: Map<Instant, MarkDown>,
        val deleted: Set<Instant>,
    ) {

        val hasChanges: Boolean
            get() = added.isNotEmpty() || changed.isNotEmpty() || deleted.isNotEmpty()
    }
}

/**
 * Mutable reference to an immutable [CircleMemory].
 * This is the only mutable holder used by the circle tools.
 */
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

    private var reviewedUpdates: List<MemoryUpdate>? = null

    override fun getNotReviewedUpdates(): MarkDown? {
        val current = memory.value
        if (!current.hasPendingChanges()) {
            return null
        }
        if (reviewedUpdates == current.updates) {
            return null
        }
        reviewedUpdates = current.updates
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

private fun MemoryUpdate.isAdd(): Boolean = fold(
    ifAdd = { _, _ -> true },
    ifReplace = { _, _ -> false },
    ifDelete = { _ -> false },
)

private fun MemoryUpdate.isAdd(
    index: Int,
): Boolean = fold(
    ifAdd = { addIndex, _ -> addIndex == index },
    ifReplace = { _, _ -> false },
    ifDelete = { _ -> false },
)

private fun MemoryUpdate.isDelete(
    index: Int,
): Boolean = fold(
    ifAdd = { _, _ -> false },
    ifReplace = { _, _ -> false },
    ifDelete = { deleteIndex -> deleteIndex == index },
)
