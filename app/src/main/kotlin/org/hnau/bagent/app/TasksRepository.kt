package org.hnau.bagent.app

import arrow.core.NonEmptyList
import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.bagent.processor.task.TaskId
import org.hnau.commons.kotlin.KeyValue

interface TasksRepository {

    val tasks: StateFlow<List<KeyValue<TaskId, TaskRepository>>>

    suspend fun createNewTask(
        initialMessages: NonEmptyList<TaskMessage.Request>
    ): TaskId
}