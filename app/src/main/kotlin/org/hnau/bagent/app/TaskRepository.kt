package org.hnau.bagent.app

import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.bagent.processor.task.TaskRecord
import org.hnau.bagent.processor.task.Timestamp

interface TaskRepository {

    val record: StateFlow<TaskRecord>

    suspend fun saveMessage(
        timestamp: Timestamp,
        message: TaskMessage,
    )

    suspend fun setArchived(isArchived: Boolean)
}