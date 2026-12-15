package org.hnau.bagent.processor.circle.memory

import arrow.core.Either
import arrow.core.raise.either
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.MemoryRecord
import org.hnau.bagent.processor.changes.DeferredChanges
import org.hnau.bagent.processor.memory.dto.CircleMemoryState
import org.hnau.bagent.processor.memory.dto.MemoryRecordId
import org.hnau.bagent.processor.memory.dto.markDown
import org.hnau.commons.gen.pipe.annotations.Pipe

class CircleMemoryDeferredChanges(
    private val dependencies: Dependencies,
    initialState: CircleMemoryState,
    private val getCurrentState: () -> CircleMemoryState,
    private val applyMemoryUpdates: suspend () -> Unit,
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
    )

    private var reviewedState: CircleMemoryState = initialState

    override fun getNotReviewedUpdatesAndMarkThemAsReviewed(): MarkDown? {
        val currentState = getCurrentState()
        if (currentState == reviewedState) {
            return null
        }
        reviewedState = currentState
        return TODO(
            """
                Added [3] Lorem ipsum
                Deleted [2] Foo
                Replaced [9] qw~~tre~~y -> ert
        """.trimIndent()
        )
    }

    override suspend fun applyUpdates(): Either<MarkDown, Unit> = either {
        applyMemoryUpdates()
    }
}