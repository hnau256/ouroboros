package org.hnau.bagent.processor.task

import org.hnau.bagent.processor.message.TaskMessage

interface TaskStorage {

    suspend fun appendMessage(message: TaskMessage)

    suspend fun updateMessage(message: TaskMessage)

    suspend fun setArchived(isArchived: Boolean)
}
