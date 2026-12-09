package org.hnau.bagent.memory.api

import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.gen.fold.annotations.Fold
import kotlin.time.Instant

@Fold
sealed interface MemoryEdit {

    data class Add(
        val content: MarkDown,
    ) : MemoryEdit

    data class Change(
        val timestamp: Instant,
        val content: MarkDown,
    ) : MemoryEdit

    data class Delete(
        val timestamp: Instant,
    ) : MemoryEdit

    data class AdvanceReadUpTo(
        val timestamp: Instant,
    ) : MemoryEdit
}
