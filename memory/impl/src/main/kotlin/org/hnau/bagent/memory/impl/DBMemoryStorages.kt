package org.hnau.bagent.memory.impl

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.memory.api.MemoryStorage
import java.util.concurrent.ConcurrentHashMap

suspend fun <O> createDBMemoryStorages(
    dbAccessor: DBAccessor,
    ownerSerializer: KSerializer<O>,
): (owner: O) -> MemoryStorage {
    val rows = dbAccessor
        .withConnection { connection -> connection.readMemoryRows() }
        .groupBy(MemoryRow::owner)
    val readUpTo = dbAccessor
        .withConnection { connection -> connection.readMemoryReadUpTo() }
    val storages = ConcurrentHashMap<String, MemoryStorage>()
    return { owner ->
        val key = Json.encodeToString(ownerSerializer, owner)
        storages.computeIfAbsent(key) { key ->
            DBMemoryStorage(
                owner = key,
                dbAccessor = dbAccessor,
                initialRecords = rows[key].orEmpty().map(MemoryRow::record),
                initialReadUpTo = readUpTo[key],
            )
        }
    }
}
