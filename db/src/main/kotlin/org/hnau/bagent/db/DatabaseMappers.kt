package org.hnau.bagent.db

import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.message.TaskMessage
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.toMapper

internal object DatabaseMappers {

    val isArchived: Mapper<Int, Boolean> = Mapper(
        direct = { it != 0 },
        reverse = { it.foldBoolean(ifTrue = { 1 }, ifFalse = { 0 }) },
    )

    val message: Mapper<String, TaskMessage> =
        JsonDB.toMapper(TaskMessage.serializer())

    val llmConnectionConfig: Mapper<String, LLMConnectionConfig> =
        JsonDB.toMapper(LLMConnectionConfig.serializer())
}
