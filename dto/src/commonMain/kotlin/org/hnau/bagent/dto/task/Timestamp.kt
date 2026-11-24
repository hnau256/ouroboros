package org.hnau.bagent.dto.task

import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.plus
import kotlin.jvm.JvmInline
import kotlin.time.Clock
import kotlin.time.Instant

@Serializable
@JvmInline
value class Timestamp(
    val milliseconds: Long,
) : Comparable<Timestamp> {

    val next: Timestamp
        get() = Timestamp(
            milliseconds = milliseconds + 1,
        )

    override fun compareTo(
        other: Timestamp,
    ): Int = milliseconds.compareTo(
        other = other.milliseconds,
    )

    companion object {

        val longMapper: Mapper<Long, Timestamp> = Mapper(
            direct = ::Timestamp,
            reverse = Timestamp::milliseconds,
        )

        val instantMapper: Mapper<Instant, Timestamp> = Mapper(
            direct = Instant::toEpochMilliseconds,
            reverse = Instant::fromEpochMilliseconds,
        ) + longMapper

        fun now(): Timestamp = Clock.System
            .now()
            .let(instantMapper.direct)
    }
}