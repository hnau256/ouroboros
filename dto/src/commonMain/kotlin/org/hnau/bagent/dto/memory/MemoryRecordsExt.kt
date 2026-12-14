package org.hnau.bagent.dto.memory

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.right
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.foldNullable

fun MemoryRecords.updatesFrom(
    other: MemoryRecords,
): List<MemoryUpdate> {

    val recordsById = associateBy { record -> record.key }

    val otherRecordsById = other.associateBy { record -> record.key }

    return buildList {
        other.forEach { record ->
            if (recordsById.containsKey(record.key)) {
                return@forEach
            }
            add(MemoryUpdate.Delete(record.key))
        }

        this@updatesFrom.forEach { record ->

            val otherRecord = otherRecordsById[record.key]
            if (otherRecord == null) {
                add(MemoryUpdate.Add(record.value))
                return@forEach
            }

            val diff = otherRecord
                .value
                .content
                .diffTo(
                    other = record.value.content,
                )
                ?: return@forEach

            add(
                MemoryUpdate.Replace(
                    id = record.key,
                    replaceFrom = diff.from,
                    replaceTo = diff.to,
                )
            )
        }
    }
}

fun MemoryRecords.applyUpdates(
    updates: List<MemoryUpdate>,
): Either<MemoryUpdateError, MemoryRecords> = either {
    updates.fold(
        initial = this@applyUpdates,
        operation = { records, update -> records.applyUpdates(update).bind() },
    )
}

fun MemoryRecords.applyUpdates(
    update: MemoryUpdate,
): Either<MemoryUpdateError, MemoryRecords> = update.fold(
    ifAdd = { content ->
        val record = KeyValue(
            key = this@applyUpdates.nextRecordId,
            value = content,
        )
        (this + record).right()
    },
    ifReplace = { id, from, to ->
        change(id, from, to)
    },
    ifDelete = { id ->
        delete(id)
    },
)

val MemoryRecords.nextRecordId: MemoryRecordId
    get() = MemoryRecordId(
        maxOfOrNull { record -> record.key.id }
            ?.plus(1)
            ?: 0,
    )

private data class StringDiff(
    val from: String,
    val to: String,
)

private fun String.diffTo(other: String): StringDiff? {
    if (this == other) {
        return null
    }

    val prefixLength = commonPrefixWith(other).length
    val suffixLength = substring(prefixLength)
        .commonSuffixWith(other.substring(prefixLength))
        .length

    val oldChangeEnd = length - suffixLength
    val newChangeEnd = other.length - suffixLength

    var changeStart = prefixLength
    while (changeStart > 0) {
        val from = substring(changeStart, oldChangeEnd)
        if (from.isNotEmpty() && indexOf(from) == changeStart) {
            break
        }
        changeStart--
    }

    return StringDiff(
        from = substring(changeStart, oldChangeEnd),
        to = other.substring(changeStart, newChangeEnd),
    )
}

private fun MemoryRecords.change(
    id: MemoryRecordId,
    from: String,
    to: String,
): Either<MemoryUpdateError, MemoryRecords> =
    editRecord(id) { record ->
        either {
            ensure(record.value.content.contains(from)) {
                MemoryUpdateError.SubstringNotFound(
                    id = id,
                    substring = from,
                )
            }

            record.copy(
                value = MemoryRecord(
                    record.value.content.replaceFirst(from, to),
                ),
            )
        }
    }

private fun MemoryRecords.delete(
    id: MemoryRecordId,
): Either<MemoryUpdateError, MemoryRecords> =
    editRecord(id) { null.right() }

private data class EditedRecords(
    val records: MemoryRecords,
    val isFound: Boolean,
)

private fun MemoryRecords.editRecord(
    id: MemoryRecordId,
    transform: (KeyValue<MemoryRecordId, MemoryRecord>) -> Either<MemoryUpdateError, KeyValue<MemoryRecordId, MemoryRecord>?>,
): Either<MemoryUpdateError, MemoryRecords> = either {

    val edited = fold(
        initial = EditedRecords(
            records = emptyList(),
            isFound = false,
        ),
    ) { edited, record ->

        if (record.key != id) {
            return@fold edited.copy(
                records = edited.records + record,
            )
        }

        edited.copy(
            records = transform(record)
                .bind()
                .foldNullable(
                    ifNull = { edited.records },
                    ifNotNull = { editedRecord ->
                        edited.records + editedRecord
                    },
                ),
            isFound = true,
        )
    }

    ensure(edited.isFound) { MemoryUpdateError.RecordNotFound(id) }
    edited.records
}
