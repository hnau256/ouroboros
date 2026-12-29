package org.hnau.ouroboros.processor.impl.asciikey

class AsciiKeyAllocator {

    private val lock = Any()

    private var nextIndex: Int = 0

    fun next(): AsciiKey = synchronized(lock) {
        val index = nextIndex
        nextIndex += 1
        AsciiKey(
            index = index,
        )
    }
}