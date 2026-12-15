package org.hnau.bagent.processor.memory.dto

import org.hnau.bagent.dto.markdown.MarkDown

val MemoryRecordId.markDown: MarkDown
    get() = MarkDown("[$id]")
