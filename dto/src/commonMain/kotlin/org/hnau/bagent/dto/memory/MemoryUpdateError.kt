package org.hnau.bagent.dto.memory

import org.hnau.commons.gen.fold.annotations.Fold

@Fold
sealed interface MemoryUpdateError {

    data class RecordNotFound(
        val id: MemoryRecordId,
    ) : MemoryUpdateError

    data class SubstringNotFound(
        val id: MemoryRecordId,
        val substring: String,
    ) : MemoryUpdateError
}
