package org.hnau.bagent.llm

import arrow.core.NonEmptyList
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.message.TaskMessage
import org.hnau.bagent.dto.task.TaskState
import org.hnau.bagent.dto.task.Timestamp
import org.hnau.commons.kotlin.KeyValue

interface LLMProcessor {

    suspend fun answer(
        config: LLMConnectionConfig?,
        history: List<KeyValue<Timestamp, TaskMessage>>,
    ): NonEmptyList<TaskState.LLM.Part>
}
