package org.hnau.bagent.dto.memory

import org.hnau.bagent.dto.markdown.MarkDown

val MemoryRecordId.markDown: MarkDown
    get() = MarkDown("[$id]")
