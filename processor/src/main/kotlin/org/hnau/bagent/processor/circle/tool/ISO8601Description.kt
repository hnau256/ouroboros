package org.hnau.bagent.processor.circle.tool

import org.hnau.bagent.dto.markdown.MarkDown

@JvmInline
value class ISO8601Description(
    val description: MarkDown,
) {
    companion object {

        val default = ISO8601Description(TODO())
    }
}