package org.hnau.bagent.dialog.impl

import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrNull
import org.hnau.bagent.dialog.api.CircleStrings
import org.hnau.bagent.dialog.api.FinishStrings
import org.hnau.bagent.dialog.api.MemoryReviewStrings
import org.hnau.bagent.dialog.api.MemoryStrings
import org.hnau.bagent.dialog.api.MemoryToolStrings
import org.hnau.bagent.dialog.api.PromptStrings
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.time.Timestamped
import org.hnau.bagent.memory.api.MemoryEdit
import org.hnau.bagent.memory.api.MemoryRecordsWithNew
import org.hnau.bagent.memory.api.MemoryStorage
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class CircleMemoryTest {

    @Test
    fun editsAreValidatedImmediatelyAndAppliedAfterReview(): Unit = runBlocking {
        val storage = FakeMemoryStorage()
        val memory = CircleMemoryHolder(
            CircleMemory.from(
                records(
                    old = listOf(record(1, "one"), record(2, "two")),
                    new = listOf(record(3, "three")),
                )
            )
        )
        val deferred = CircleMemoryDeferredChanges(
            memory = memory,
            storage = storage,
            strings = strings,
        )

        assertEquals(listOf(1, 2), memory.value.old.map { it.index })
        assertEquals(listOf(3), memory.value.new.map { it.index })

        val addedIndex = memory.add(MarkDown("added"))
        assertEquals(4, addedIndex)

        assertTrue(memory.replace(4, MarkDown("added changed")).isRight())
        assertTrue(memory.replace(3, MarkDown("three changed")).isRight())
        assertTrue(memory.replace(999, MarkDown("x")).isLeft())

        assertTrue(memory.delete(1).isRight())
        assertTrue(memory.replace(1, MarkDown("x")).isLeft())
        assertTrue(memory.delete(1).isLeft())

        assertNotNull(deferred.getNotReviewedUpdates())
        assertNull(deferred.getNotReviewedUpdates())

        deferred.applyUpdates()

        assertEquals(
            expected = listOf(
                MemoryEdit.AdvanceReadUpTo(record(3, "three").timestamp),
                MemoryEdit.Delete(record(1, "one").timestamp),
                MemoryEdit.Change(record(3, "three").timestamp, MarkDown("three changed")),
                MemoryEdit.Add(MarkDown("added changed")),
            ),
            actual = storage.edits,
        )
    }

    @Test
    fun allNewRecordsAreMarkedOld(): Unit = runBlocking {
        val storage = FakeMemoryStorage()
        val memory = CircleMemoryHolder(
            CircleMemory.from(
                records(
                    old = emptyList(),
                    new = listOf(record(1, "event")),
                )
            )
        )
        val deferred = CircleMemoryDeferredChanges(memory, storage, strings)

        assertTrue(memory.delete(1).isRight())

        assertNotNull(deferred.getNotReviewedUpdates())
        assertNull(deferred.getNotReviewedUpdates())
        deferred.applyUpdates()

        assertEquals(
            expected = listOf<MemoryEdit>(
                MemoryEdit.AdvanceReadUpTo(record(1, "event").timestamp),
                MemoryEdit.Delete(record(1, "event").timestamp),
            ),
            actual = storage.edits,
        )
    }

    @Test
    fun finishWithoutChangesOnlyAdvancesReadUpTo(): Unit = runBlocking {
        val storage = FakeMemoryStorage()
        val memory = CircleMemoryHolder(
            CircleMemory.from(
                records(
                    old = emptyList(),
                    new = listOf(record(1, "event")),
                )
            )
        )
        val deferred = CircleMemoryDeferredChanges(memory, storage, strings)

        assertNull(deferred.getNotReviewedUpdates())
        deferred.applyUpdates()

        assertEquals(
            expected = listOf<MemoryEdit>(MemoryEdit.AdvanceReadUpTo(record(1, "event").timestamp)),
            actual = storage.edits,
        )
    }

    @Test
    fun addedAndDeletedRecordLeavesNoPendingChanges(): Unit = runBlocking {
        val memory = CircleMemoryHolder(
            CircleMemory.from(
                records(
                    old = emptyList(),
                    new = listOf(record(1, "event")),
                )
            )
        )

        val index = memory.add(MarkDown("temporary"))
        assertTrue(memory.delete(index).isRight())
        assertTrue(!memory.value.hasPendingChanges())
    }

    private fun records(
        old: List<Timestamped<MarkDown>>,
        new: List<Timestamped<MarkDown>>,
    ): MemoryRecordsWithNew = MemoryRecordsWithNew(
        old = old,
        new = new.toNonEmptyListOrNull() ?: error("Expected non-empty new records"),
    )

    private fun record(
        seconds: Long,
        text: String,
    ): Timestamped<MarkDown> = Timestamped(
        timestamp = Instant.fromEpochSeconds(seconds),
        value = MarkDown(text),
    )

    private class FakeMemoryStorage : MemoryStorage {

        val edits: MutableList<MemoryEdit> = mutableListOf()

        override suspend fun getRecordsWithNew(): MemoryRecordsWithNew =
            error("Not used in this test")

        override suspend fun edit(
            edits: NonEmptyList<MemoryEdit>,
        ) {
            this.edits += edits
        }
    }

    private companion object {

        val strings = CircleStrings(
            prompt = PromptStrings(
                system = MarkDown(""),
                instruction = MarkDown(""),
                llmNotConfigured = MarkDown(""),
                memory = { _, _ -> MarkDown("") },
                plainTextDoesNotEndCircle = MarkDown(""),
            ),
            memory = MemoryStrings(
                tools = MemoryToolStrings(
                    addDescription = MarkDown(""),
                    replaceDescription = MarkDown(""),
                    deleteDescription = MarkDown(""),
                    addSuccess = { MarkDown("") },
                    replaceSuccess = { MarkDown("") },
                    deleteSuccess = { MarkDown("") },
                    recordNotFound = { MarkDown("") },
                    recordAlreadyDeleted = { MarkDown("") },
                ),
                review = MemoryReviewStrings(
                    header = MarkDown("Pending memory changes:"),
                    deletedHeader = MarkDown("Deleted records:"),
                    addedHeader = MarkDown("Added records:"),
                    changedHeader = MarkDown("Changed records:"),
                    deletedItem = { index -> MarkDown("- $index") },
                    addedItem = { index, content -> MarkDown("- $index: ${content.text}") },
                    changedItem = { index, content -> MarkDown("- $index: ${content.text}") },
                    newRecordsWillBeMarkedRead = MarkDown(""),
                ),
            ),
            finish = FinishStrings(
                toolDescription = MarkDown(""),
                handledByRuntime = MarkDown(""),
                mustBeAlone = MarkDown(""),
                callAgain = MarkDown(""),
            ),
        )
    }
}
