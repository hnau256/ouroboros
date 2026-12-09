package org.hnau.bagent.dto.memory

import org.hnau.commons.gen.fold.annotations.Fold

@Fold
sealed interface MemoryUpdate {

    data class Add(
        val content: MemoryRecord,
    ) : MemoryUpdate

    data class Replace(
        val id: MemoryRecordId,
        val replaceFrom: String,
        val replaceTo: String,
    ) : MemoryUpdate

    data class Delete(
        val id: MemoryRecordId,
    ) : MemoryUpdate
}
