package org.hnau.bagent.processor.circle.memory

import org.hnau.bagent.dto.memory.MemoryRecordAge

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