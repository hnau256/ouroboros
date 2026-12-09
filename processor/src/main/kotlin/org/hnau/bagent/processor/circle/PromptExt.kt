package org.hnau.bagent.processor.circle

import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.kotlin.KeyValue

internal fun List<KeyValue<String, MarkDown>>.toPrompt(): MarkDown = joinToString(
    separator = "\n\n",
) { (val title = key, val content = value) ->
    "#$title\n${content.text}"
}.let(::MarkDown)

internal fun Iterable<MarkDown>.joinToMarkDown(
    separator: String = "\n\n",
): MarkDown = joinToString(
    separator = separator,
) { content ->
    content.text
}.let(::MarkDown)
