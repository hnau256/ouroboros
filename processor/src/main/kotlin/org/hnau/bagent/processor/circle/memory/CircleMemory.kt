package org.hnau.bagent.processor.circle.memory

import ai.koog.agents.core.tools.ToolRegistry
import arrow.core.Either
import arrow.core.raise.either
import org.hnau.bagent.i18n.MemoryStrings
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.MemoryRecordId
import org.hnau.bagent.dto.memory.MemoryState
import org.hnau.bagent.dto.memory.MemoryUpdate
import org.hnau.bagent.dto.memory.MemoryUpdateError
import org.hnau.bagent.dto.memory.applyUpdates
import org.hnau.bagent.processor.circle.joinToMarkDown
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Mutable
import org.hnau.commons.kotlin.foldNullable

class CircleMemory(
    initialState: MemoryState,
    dependencies: Dependencies,
    updateMemory: suspend (
        updates: List<MemoryUpdate>,
        readUpTo: MemoryRecordId?,
    ) -> Either<MemoryUpdateError, MemoryState>,
) {

    @Pipe
    interface Dependencies {

        val memoryStrings: MemoryStrings

        fun deferredChanges(): CircleMemoryDeferredChanges.Dependencies

        fun tools(
            addUpdate: (MemoryUpdate) -> Either<MemoryUpdateError, Unit>,
        ): CircleMemoryTools.Dependencies
    }

    private val state: Mutable<MemoryStateOverwrite> = MemoryStateOverwrite(
        reviewed = initialState.records,
        notReviewed = initialState.records,
    ).let(::Mutable)

    val deferredChanges = CircleMemoryDeferredChanges(
        dependencies = dependencies.deferredChanges(),
        currentMemoryState = initialState,
        state = state,
        updateMemory = updateMemory,
    )

    val tools: ToolRegistry = CircleMemoryTools.create(
        dependencies = dependencies.tools(
            addUpdate = {
                either {
                    state.value = state.value.copy(
                        notReviewed = state
                            .value
                            .notReviewed
                            .applyUpdates(it)
                            .bind()
                    )
                }
            },
        )
    )

    val prompt: MarkDown = initialState
        .records
        .partition { record ->
            initialState.readUpTo.foldNullable(
                ifNull = { false },
                ifNotNull = { readUpTo -> record.key.id <= readUpTo.id },
            )
        }
        .let { (val oldRecords = first, val newRecords = second) ->
            listOf(
                dependencies.memoryStrings.instruction,
                dependencies.memoryStrings.prompt(oldRecords, newRecords),
            ).joinToMarkDown()
        }
}

