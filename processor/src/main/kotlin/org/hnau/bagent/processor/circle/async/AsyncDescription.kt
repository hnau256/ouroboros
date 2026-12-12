package org.hnau.bagent.processor.circle.async

import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.markdown.MarkDown

@Serializable
@JvmInline
value class AsyncDescription(
    val markDown: MarkDown,
)