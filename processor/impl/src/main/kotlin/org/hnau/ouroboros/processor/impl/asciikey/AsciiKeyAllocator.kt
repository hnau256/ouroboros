package org.hnau.ouroboros.processor.impl.asciikey

import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.db.settings.Setting
import org.hnau.ouroboros.dto.asciikey.AsciiKey

class AsciiKeyAllocator(
    private val lastKey: Setting<AsciiKey?>,
) {

    suspend fun next(): AsciiKey = lastKey.update { current ->
        val next = current.foldNullable(
            ifNull = { AsciiKey(0) },
            ifNotNull = { key ->
                key.nextOrNull()
                    ?: error("AsciiKey space is exhausted.")
            },
        )
        next to next
    }
}
