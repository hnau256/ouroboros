package org.hnau.bagent.processor.circle.memory

import arrow.core.Either
import arrow.core.NonEmptyList
import arrow.core.raise.either
import arrow.core.toNonEmptyListOrNull
import org.hnau.bagent.i18n.MemoryStrings
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.MemoryRecordId
import org.hnau.bagent.dto.memory.MemoryState
import org.hnau.bagent.dto.memory.MemoryUpdate
import org.hnau.bagent.dto.memory.MemoryUpdateError
import org.hnau.bagent.dto.memory.fold
import org.hnau.bagent.dto.memory.updatesFrom
import org.hnau.bagent.processor.changes.DeferredChanges
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Mutable

class CircleMemoryDeferredChanges(
    private val dependencies: Dependencies,
    private var currentMemoryState: MemoryState,
    private val state: Mutable<MemoryStateOverwrite>,
    private val updateMemory: suspend (
        updates: List<MemoryUpdate>,
        readUpTo: MemoryRecordId?,
    ) -> Either<MemoryUpdateError, MemoryState>,
) : DeferredChanges {

    @Pipe
    interface Dependencies {

        val memoryStrings: MemoryStrings
    }

    override fun getNotReviewedUpdatesAndMarkThemAsReviewed(): MarkDown? = state
        .getNotReviewedUpdatesAndMarkThemAsReviewed()
        ?.let { nonEmptyUpdates ->
            val strings = dependencies.memoryStrings
            nonEmptyUpdates.joinToString(
                separator = "\n",
            ) { update ->
                update
                    .fold(
                        ifAdd = { content ->
                            strings.review.addedItem(content)
                        },
                        ifReplace = { id, from, to ->
                            strings.review.changedItem(id, from, to)
                        },
                        ifDelete = { id ->
                            strings.review.deletedItem(id)
                        },
                    )
                    .text
            }
                .let(::MarkDown)
        }

    override suspend fun applyUpdates(): Either<MarkDown, Unit> = either {
        currentMemoryState = updateMemory(
            state
                .value
                .notReviewed
                .updatesFrom(currentMemoryState.records),
            currentMemoryState.records.maxOfOrNull { record ->
                record.key.id
            }?.let(::MemoryRecordId)
        )
            .mapLeft { error ->
                error.describe(
                    strings = dependencies.memoryStrings,
                )
            }
            .bind()
    }
}

private fun Mutable<MemoryStateOverwrite>.getNotReviewedUpdatesAndMarkThemAsReviewed(): NonEmptyList<MemoryUpdate>? {

    val current = value

    val updates = current.notReviewed
        .updatesFrom(current.reviewed)
        .toNonEmptyListOrNull()
        ?: return null

    val newReviewed = current.reviewed + current.notReviewed
    value = MemoryStateOverwrite(
        reviewed = newReviewed,
        notReviewed = newReviewed,
    )

    return updates
}