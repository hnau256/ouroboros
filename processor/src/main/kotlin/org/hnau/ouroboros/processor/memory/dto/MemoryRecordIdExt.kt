package org.hnau.ouroboros.processor.memory.dto

import org.hnau.ouroboros.dto.markdown.MarkDown

val MemoryRecordId.markDown: MarkDown
    get() = MarkDown("[$id]")
