package org.hnau.bagent.db

import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.toMapper
import kotlin.time.Instant

internal object DatabaseMappers {

    val instant: Mapper<Long, Instant> = Mapper(
        direct = Instant::fromEpochMilliseconds,
        reverse = Instant::toEpochMilliseconds,
    )

    val llmConnectionConfig: Mapper<String, LLMConnectionConfig> =
        JsonDB.toMapper(LLMConnectionConfig.serializer())
}
