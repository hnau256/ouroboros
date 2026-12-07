package org.hnau.bagent.memory.api

import arrow.core.NonEmptyList

interface MemoryStorage {

    suspend fun getRecordsWithNew(): MemoryRecordsWithNew

    suspend fun edit(
        edits: NonEmptyList<MemoryEdit>,
    )
}
