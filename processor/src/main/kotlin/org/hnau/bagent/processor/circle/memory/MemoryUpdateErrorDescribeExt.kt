package org.hnau.bagent.processor.circle.memory

import org.hnau.bagent.i18n.MemoryStrings
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.MemoryUpdateError
import org.hnau.bagent.dto.memory.fold

internal fun MemoryUpdateError.describe(
    strings: MemoryStrings,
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