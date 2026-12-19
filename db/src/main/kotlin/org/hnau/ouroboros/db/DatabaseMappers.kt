package org.hnau.ouroboros.db

import org.hnau.commons.kotlin.mapper.Mapper
import kotlin.time.Instant

internal object DatabaseMappers {

    val instant: Mapper<Long, Instant> = Mapper(
        direct = Instant::fromEpochMilliseconds,
        reverse = Instant::toEpochMilliseconds,
    )
}
