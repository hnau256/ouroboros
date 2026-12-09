package org.hnau.bagent.memory.impl

import org.hnau.bagent.db.settings.Settings
import org.hnau.bagent.memory.api.MemoryStorage

suspend fun createDBMemoryStorage(
    settings: Settings,
): MemoryStorage = DBMemoryStorage(
    state = settings.memory,
)
