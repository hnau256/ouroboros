package org.hnau.bagent.processor.circle.memory

import org.hnau.bagent.dto.memory.MemoryRecords

data class MemoryStateOverwrite(
    val reviewed: MemoryRecords,
    val notReviewed: MemoryRecords,
)