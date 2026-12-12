package org.hnau.bagent.processor.circle.async

import org.hnau.bagent.dto.markdown.MarkDown

@JvmInline
value class AsyncResult(
    val markDown: MarkDown,
)