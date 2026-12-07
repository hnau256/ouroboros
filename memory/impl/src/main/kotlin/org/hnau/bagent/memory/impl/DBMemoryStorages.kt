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
    val storages = ConcurrentHashMap<String, MemoryStorage>()
    return { owner ->
        val key = Json.encodeToString(ownerSerializer, owner)
        storages.computeIfAbsent(key) { key ->
            val (new, old) = rows[key].orEmpty().partition(MemoryRow::isNew)
            DBMemoryStorage(
                owner = key,
                dbAccessor = dbAccessor,
                initialOld = old.map(MemoryRow::record),
                initialNew = new.map(MemoryRow::record),
            )
        }
    }
}
