package org.hnau.ouroboros.processor.impl.circle.memory

import arrow.core.Either
import arrow.core.raise.either
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.impl.changes.DeferredChanges
import org.hnau.ouroboros.processor.impl.changes.ReviewedAndNot

internal class CircleMemoryDeferredChanges(
    private val getState: () -> ReviewedAndNot<CircleMemoryState>,
    private val markReviewed: () -> Unit,
    private val applyMemoryUpdates: suspend () -> Unit,
) : DeferredChanges {

    override fun getNotReviewedUpdatesAndMarkThemAsReviewed(): MarkDown? {
        val state = getState()
        val previousState = state.reviewed
        val currentState = state.notReviewed
        if (currentState == previousState) {
            return null
        }
        markReviewed()
        val previousContentById = previousState.associate { record ->
            record.key to record.value.content
        }
        val currentContentById = currentState.associate { record ->
            record.key to record.value.content
        }
        val changes = buildList {
            currentState.forEach { record ->
                val currentContent = record.value
                previousContentById[record.key].foldNullable(
                    ifNull = {
                        add(
                            MarkDown("- added ${record.key.code}: ${currentContent.content}")
                        )
                    },
                    ifNotNull = { previousContent ->
                        if (previousContent == currentContent.content) {
                            return@foldNullable
                        }
                        add(
                            MarkDown(
                                "- changed ${record.key.code}: " +
                                        "$previousContent -> ${currentContent.content}"
                            )
                        )
                    },
                )
            }
            previousState.forEach { record ->
                if (record.key !in currentContentById) {
                    add(MarkDown("- deleted ${record.key.code}"))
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