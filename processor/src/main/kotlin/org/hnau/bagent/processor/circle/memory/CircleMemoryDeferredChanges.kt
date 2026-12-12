package org.hnau.bagent.processor.circle.memory

import arrow.core.Either
import arrow.core.NonEmptyList
import arrow.core.raise.either
import arrow.core.toNonEmptyListOrNull
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.MemoryRecord
import org.hnau.bagent.dto.memory.MemoryRecordId
import org.hnau.bagent.dto.memory.MemoryState
import org.hnau.bagent.dto.memory.MemoryUpdate
import org.hnau.bagent.dto.memory.MemoryUpdateError
import org.hnau.bagent.dto.memory.fold
import org.hnau.bagent.dto.memory.markDown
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

        val strings: Strings
    }

    data class Strings(
        val addedItem: (content: MemoryRecord) -> MarkDown = { content ->
            MarkDown("- added: ${content.content}")
        },
        val changedItem: (id: MemoryRecordId, from: String, to: String) -> MarkDown = { id, from, to ->
            MarkDown("- changed ${id.markDown.text}: $from -> $to")
        },
        val deletedItem: (id: MemoryRecordId) -> MarkDown = { id ->
            MarkDown("- deleted ${id.markDown.text}")
        },
        val errors: MemoryUpdateErrorStrings = MemoryUpdateErrorStrings(),
    )

    data class MemoryUpdateErrorStrings(
        val recordNotFound: (id: MemoryRecordId) -> MarkDown = { id ->
            MarkDown("Memory record ${id.markDown.text} is not found.")
        },
        val substringNotFound: (id: MemoryRecordId, substring: String) -> MarkDown = { id, substring ->
            MarkDown("Substring \"$substring\" is not found in memory record ${id.markDown.text}.")
        },
    )

    override fun getNotReviewedUpdatesAndMarkThemAsReviewed(): MarkDown? = state
        .getNotReviewedUpdatesAndMarkThemAsReviewed()
        ?.let { nonEmptyUpdates ->
            val strings = dependencies.strings
            nonEmptyUpdates.joinToString(
                separator = "\n",
            ) { update ->
                update
                    .fold(
                        ifAdd = { content ->
                            strings.addedItem(content)
                        },
                        ifReplace = { id, from, to ->
                            strings.changedItem(id, from, to)
                        },
                        ifDelete = { id ->
                            strings.deletedItem(id)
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
                    strings = dependencies.strings.errors,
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

    value = MemoryStateOverwrite(
        reviewed = current.notReviewed,
        notReviewed = current.notReviewed,
    )

    return updates
}
