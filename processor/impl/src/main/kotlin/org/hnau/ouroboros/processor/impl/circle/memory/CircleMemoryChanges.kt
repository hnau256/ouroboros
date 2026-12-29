package org.hnau.ouroboros.processor.impl.circle.memory

import arrow.core.toNonEmptyListOrNull
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.api.memory.MemoryRecord
import org.hnau.ouroboros.processor.api.memory.MemoryRecordId

internal class CircleMemoryChanges(
    private val initialRecords: Map<MemoryRecordId, MemoryRecord>,
    private val getCurrentRecords: () -> Map<MemoryRecordId, MemoryRecord>,
    private val applyMemoryUpdates: suspend () -> Unit,
) {

    fun describeUpdates(): MarkDown? = buildList {
        val currentRecords = getCurrentRecords()
        currentRecords.forEach { (val id = key, val record = value) ->
            initialRecords[id].foldNullable(
                ifNull = {
                    add(
                        MarkDown("- added ${id.key.code}: ${record.content}")
                    )
                },
                ifNotNull = { initialRecord ->
                    if (initialRecord == record) {
                        return@foldNullable
                    }
                    add(
                        MarkDown(
                            "- changed ${id.key.code}: " +
                                    "${initialRecord.content} -> ${record.content}"
                        )
                    )
                },
            )
        }
        initialRecords.forEach { (val id = key) ->
            if (id !in currentRecords) {
                add(MarkDown("- deleted ${id.key.code}"))
            }
        }
    }
        .toNonEmptyListOrNull()
        ?.joinToString(separator = "\n") { change -> change.text }
        ?.let(::MarkDown)

    suspend fun applyUpdates() {
        applyMemoryUpdates()
    }
}
