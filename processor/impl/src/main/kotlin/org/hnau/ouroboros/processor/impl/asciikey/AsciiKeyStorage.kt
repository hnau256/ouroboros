package org.hnau.ouroboros.processor.impl.asciikey

import arrow.core.Option
import arrow.core.getOrNone

class AsciiKeyStorage<T>(
    private val allocator: AsciiKeyAllocator,
) {

    private val lock = Any()

    private var entries: Map<AsciiKey, T> = emptyMap()

    fun put(
        value: T,
    ): AsciiKey {
        val key = allocator.next()
        synchronized(lock) {
            entries = entries + (key to value)
        }
        return key
    }

    operator fun get(
        key: AsciiKey,
    ): Option<T> = synchronized(lock) {
        entries.getOrNone(
            key = key,
        )
    }
}