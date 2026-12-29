package org.hnau.ouroboros.processor.impl.changes

import arrow.core.toNonEmptyListOrNull
import org.hnau.commons.kotlin.KeyValue
import org.hnau.ouroboros.dto.markdown.MarkDown

internal class CircleChanges(
    private val parts: List<Part>,
) {

    class Part(
        val title: String,
        val describeUpdates: () -> MarkDown?,
        val applyUpdates: suspend () -> Unit,
    )

    fun describeUpdates(): MarkDown? = parts
        .mapNotNull { part ->
            part
                .describeUpdates()
                ?.let { description ->
                    KeyValue(
                        key = part.title,
                        value = description,
                    )
                }
        }
        .toNonEmptyListOrNull()
        ?.joinToString(separator = "\n\n") { (val title = key, val description = value) ->
            "#$title:\n${description.text}"
        }
        ?.let(::MarkDown)

    suspend fun applyUpdates() {
        parts.forEach { part ->
            part.applyUpdates()
        }
    }
}
