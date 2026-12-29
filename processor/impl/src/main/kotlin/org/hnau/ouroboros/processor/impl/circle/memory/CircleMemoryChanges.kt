package org.hnau.ouroboros.processor.impl.circle.memory

import arrow.core.toNonEmptyListOrNull
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.dto.markdown.MarkDown

internal class CircleMemoryChanges(
    private val initialRecords: CircleMemoryState,
    private val getCurrentRecords: () -> CircleMemoryState,
    private val applyMemoryUpdates: suspend () -> Unit,
) {

    fun describeUpdates(): MarkDown? {
        val currentRecords = getCurrentRecords()
        val initialContentByKey = initialRecords.associate { record ->
            record.key to record.value.content
        }
        val currentContentByKey = currentRecords.associate { record ->
            record.key to record.value.content
        }
        return buildList {
            currentRecords.forEach { record ->
                val currentContent = record.value
                initialContentByKey[record.key].foldNullable(
                    ifNull = {
                        add(
                            MarkDown("- added ${record.key.code}: ${currentContent.content}")
                        )
                    },
                    ifNotNull = { initialContent ->
                        if (initialContent == currentContent.content) {
                            return@foldNullable
                        }
                        add(
                            MarkDown(
                                "- changed ${record.key.code}: " +
                                        "$initialContent -> ${currentContent.content}"
                            )
                        )
                    },
                )
            }
            initialRecords.forEach { record ->
                if (record.key !in currentContentByKey) {
                    add(MarkDown("- deleted ${record.key.code}"))
                }
            }
        }
            .toNonEmptyListOrNull()
            ?.joinToString(separator = "\n") { change -> change.text }
            ?.let(::MarkDown)
    }

    suspend fun applyUpdates() {
        applyMemoryUpdates()
    }
}
