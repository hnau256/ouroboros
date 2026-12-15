package org.hnau.bagent.processor.circle.memory

import arrow.core.Either
import arrow.core.raise.either
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.MemoryRecord
import org.hnau.bagent.processor.changes.DeferredChanges
import org.hnau.bagent.processor.memory.dto.MemoryRecordId
import org.hnau.bagent.processor.memory.dto.markDown
import org.hnau.commons.kotlin.foldNullable

class CircleMemoryDeferredChanges(
    initialState: CircleMemoryState,
    private val getCurrentState: () -> CircleMemoryState,
    private val applyMemoryUpdates: suspend () -> Unit,
) : DeferredChanges {

    private var reviewedState: CircleMemoryState = initialState

    override fun getNotReviewedUpdatesAndMarkThemAsReviewed(): MarkDown? {
        val currentState = getCurrentState()
        if (currentState == reviewedState) {
            return null
        }
        val previousState = reviewedState
        reviewedState = currentState
        val previousContentById = previousState.associate { record ->
            record.key to record.value.value.content
        }
        val currentContentById = currentState.associate { record ->
            record.key to record.value.value.content
        }
        val changes = buildList {
            currentState.forEach { record ->
                val currentContent = record.value.value
                previousContentById[record.key].foldNullable(
                    ifNull = {
                        add(addedItem(record.key, currentContent))
                    },
                    ifNotNull = { previousContent ->
                        if (previousContent == currentContent.content) {
                            return@foldNullable
                        }
                        add(
                            changedItem(
                                record.key,
                                previousContent,
                                currentContent.content,
                            )
                        )
                    },
                )
            }
            previousState.forEach { record ->
                if (record.key !in currentContentById) {
                    add(deletedItem(record.key))
                }
            }
        }
        if (changes.isEmpty()) {
            return null
        }
        return changes
            .joinToString(separator = "\n") { change -> change.text }
            .let(::MarkDown)
    }

    override suspend fun applyUpdates(): Either<MarkDown, Unit> = either {
        applyMemoryUpdates()
    }
}

private fun addedItem(id: MemoryRecordId, content: MemoryRecord): MarkDown =
    MarkDown("- added ${id.markDown.text}: ${content.content}")

private fun changedItem(id: MemoryRecordId, from: String, to: String): MarkDown =
    MarkDown("- changed ${id.markDown.text}: $from -> $to")

private fun deletedItem(id: MemoryRecordId): MarkDown =
    MarkDown("- deleted ${id.markDown.text}")
