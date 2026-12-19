package org.hnau.ouroboros.processor.circle.memory

import arrow.core.Either
import arrow.core.raise.either
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.changes.DeferredChanges
import org.hnau.ouroboros.processor.memory.dto.MemoryRecordId
import org.hnau.ouroboros.processor.memory.dto.markDown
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
                        add(
                            MarkDown("- added ${record.key.markDown.text}: ${currentContent.content}")
                        )
                    },
                    ifNotNull = { previousContent ->
                        if (previousContent == currentContent.content) {
                            return@foldNullable
                        }
                        add(
                            MarkDown(
                                "- changed ${record.key.markDown.text}: " +
                                        "$previousContent -> ${currentContent.content}"
                            )
                        )
                    },
                )
            }
            previousState.forEach { record ->
                if (record.key !in currentContentById) {
                    add(MarkDown("- deleted ${record.key.markDown.text}"))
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
