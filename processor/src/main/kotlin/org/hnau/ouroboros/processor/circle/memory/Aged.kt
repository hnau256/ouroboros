package org.hnau.ouroboros.processor.circle.memory

import org.hnau.ouroboros.dto.memory.MemoryRecordAge

data class Aged<out T>(
    val age: MemoryRecordAge,
    val value: T,
) {

    inline fun <O> map(
        transform: (T) -> O,
    ): Aged<O> = Aged(
        age = age,
        value = value.let(transform),
    )
}