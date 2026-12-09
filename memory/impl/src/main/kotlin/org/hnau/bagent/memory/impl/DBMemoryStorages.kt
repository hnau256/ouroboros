package org.hnau.bagent.memory.impl

import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.json.Json
import org.hnau.bagent.db.settings.Settings
import org.hnau.bagent.db.settings.map
import org.hnau.bagent.db.settings.withDefault
import org.hnau.bagent.memory.api.MemoryStorage
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.toMapper

private const val MemoryStateKey = "memory"

private val memoryJson: Json = Json {
    encodeDefaults = true
    ignoreUnknownKeys = true
}

private val memoryStateMapper: Mapper<String, MemoryState> =
    memoryJson.toMapper(MemoryState.serializer())

suspend fun createDBMemoryStorage(
    scope: CoroutineScope,
    settings: Settings,
): MemoryStorage = DBMemoryStorage(
    state = settings[MemoryStateKey]
        .map(scope, memoryStateMapper)
        .withDefault(scope) { MemoryState.Empty },
)
