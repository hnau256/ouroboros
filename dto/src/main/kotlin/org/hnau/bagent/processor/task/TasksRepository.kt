package org.hnau.bagent.processor.task

import arrow.core.NonEmptyList
import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.commons.kotlin.KeyValue

interface TasksRepository {

    val tasks: StateFlow<List<KeyValue<TaskId, TaskInfo>>>

    suspend fun createNewTask(
        initialMessages: NonEmptyList<TaskMessage.Kind.Request>
    )

}