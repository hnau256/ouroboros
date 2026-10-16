package org.hnau.bagent.processor.db

import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.toMapper
import kotlin.time.Instant

internal object DatabaseMappers {

    val isArchived: Mapper<Int, Boolean> = Mapper(
        direct = { it != 0 },
        reverse = { it.foldBoolean(ifTrue = { 1 }, ifFalse = { 0 }) },
    )

    val timestamp: Mapper<Long, Instant> = Mapper(
        direct = Instant::fromEpochMilliseconds,
        reverse = Instant::toEpochMilliseconds,
    )

    val messageKind: Mapper<String, TaskMessage.Kind> =
        JsonDB.toMapper(TaskMessage.Kind.serializer())
}
