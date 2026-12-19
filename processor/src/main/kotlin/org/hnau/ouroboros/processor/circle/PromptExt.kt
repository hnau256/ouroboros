package org.hnau.ouroboros.processor.circle

import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.commons.kotlin.KeyValue

internal fun List<KeyValue<String, MarkDown>>.toPrompt(): MarkDown = joinToString(
    separator = "\n\n",
) { (val title = key, val content = value) ->
    "#$title\n${content.text}"
}.let(::MarkDown)
