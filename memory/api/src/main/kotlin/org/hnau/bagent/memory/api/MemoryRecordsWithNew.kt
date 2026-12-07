package org.hnau.bagent.memory.api

import arrow.core.NonEmptyList
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.time.Timestamped

data class MemoryRecordsWithNew(
    val old: List<Timestamped<MarkDown>>,
    val new: NonEmptyList<Timestamped<MarkDown>>,
)
