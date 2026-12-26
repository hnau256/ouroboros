package org.hnau.ouroboros.processor.impl.circle

import org.hnau.commons.kotlin.KeyValue
import org.hnau.ouroboros.dto.markdown.MarkDown

internal fun List<KeyValue<String, MarkDown>>.toPrompt(): MarkDown = joinToString(
    separator = "\n\n",
) { (val title = key, val content = value) ->
    "#$title\n${content.text}"
}.let(::MarkDown)
