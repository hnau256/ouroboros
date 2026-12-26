package org.hnau.ouroboros.processor.impl.memory.dto

import org.hnau.ouroboros.dto.markdown.MarkDown

internal val MemoryRecordId.markDown: MarkDown
    get() = MarkDown("[$id]")
