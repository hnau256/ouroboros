package org.hnau.bagent.processor.task

import arrow.core.NonEmptyList
import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.commons.kotlin.KeyValue

interface TasksStorage {

    suspend fun getTaskRecords(): List<KeyValue<TaskId, TaskRecord>>

    suspend fun createTask(
        taskId: TaskId,
        messages: NonEmptyList<KeyValue<Timestamp, TaskMessage>>,
    )

    fun getTaskStorage(taskId: TaskId): TaskStorage
}
