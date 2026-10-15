package org.hnau.bagent.processor

import org.hnau.bagent.processor.dto.TaskMessage

interface TaskStorage {

    suspend fun appendMessage(message: TaskMessage)

    suspend fun updateMessage(message: TaskMessage)

    suspend fun setArchived(isArchived: Boolean)
}
