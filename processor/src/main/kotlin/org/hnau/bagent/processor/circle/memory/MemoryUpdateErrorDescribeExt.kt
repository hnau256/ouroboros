package org.hnau.bagent.processor.circle.memory

import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.MemoryUpdateError
import org.hnau.bagent.dto.memory.fold

internal fun MemoryUpdateError.describe(
    strings: CircleMemoryDeferredChanges.MemoryUpdateErrorStrings,
): MarkDown = fold(
    ifRecordNotFound = { id ->
        strings.recordNotFound(
            id,
        )
    },
    ifSubstringNotFound = { id, substring ->
        strings.substringNotFound(
            id,
            substring
        )
    },
)
