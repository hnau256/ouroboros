package org.hnau.bagent.db

import org.hnau.bagent.dto.message.TaskMessage
import org.hnau.bagent.dto.task.Timestamp

interface TaskMediator {

    suspend fun saveMessage(
        timestamp: Timestamp,
        message: TaskMessage,
    )

    suspend fun setArchived(
        isArchived: Boolean,
    )
}