package org.hnau.bagent.memory.impl

import kotlinx.coroutines.CoroutineScope
import org.hnau.bagent.db.settings.Settings
import org.hnau.bagent.db.settings.map
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.db.utils.epochMicroseconds
import org.hnau.bagent.db.utils.instantFromEpochMicroseconds
import org.hnau.bagent.memory.api.MemoryStorage
import org.hnau.commons.kotlin.mapper.Mapper
import kotlin.time.Instant

private const val MemoryReadUpToKey = "memory_read_up_to"

private val memoryReadUpToMapper: Mapper<String, Instant> = Mapper(
    direct = { raw -> instantFromEpochMicroseconds(raw.toLong()) },
    reverse = { instant -> instant.epochMicroseconds.toString() },
)

suspend fun createDBMemoryStorage(
    scope: CoroutineScope,
    owner: String,
    dbAccessor: DBAccessor,
    settings: Settings,
): MemoryStorage {
    val records = dbAccessor
        .withConnection { connection -> connection.readMemoryRows(owner) }
        .map(MemoryRow::record)
    return DBMemoryStorage(
        owner = owner,
        dbAccessor = dbAccessor,
        initialRecords = records,
        readUpTo = settings[MemoryReadUpToKey].map(scope, memoryReadUpToMapper),
    )
}
