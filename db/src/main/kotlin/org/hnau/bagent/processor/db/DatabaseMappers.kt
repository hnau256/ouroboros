package org.hnau.bagent.processor.db

import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.bagent.processor.task.Timestamp
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.toMapper

internal object DatabaseMappers {

    val isArchived: Mapper<Int, Boolean> = Mapper(
        direct = { it != 0 },
        reverse = { it.foldBoolean(ifTrue = { 1 }, ifFalse = { 0 }) },
    )

    val messageKind: Mapper<String, TaskMessage.Kind> =
        JsonDB.toMapper(TaskMessage.Kind.serializer())
}
