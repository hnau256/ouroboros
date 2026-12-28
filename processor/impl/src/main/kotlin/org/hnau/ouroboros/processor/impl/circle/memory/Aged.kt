package org.hnau.ouroboros.processor.impl.circle.memory

import org.hnau.ouroboros.processor.api.memory.MemoryRecordAge

internal data class Aged<out T>(
    internal val age: MemoryRecordAge,
    internal val value: T,
) {

    internal inline fun <O> map(
        transform: (T) -> O,
    ): Aged<O> = Aged(
        age = age,
        value = value.let(transform),
    )
}