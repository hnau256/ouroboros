package org.hnau.bagent.db

import org.hnau.bagent.dto.message.TaskMessage

interface TaskMediator {

    suspend fun addNewMessage(
        message: TaskMessage,
    )

    suspend fun updateLastMessage(
        update: TaskMessage.() -> TaskMessage,
    )

    suspend fun setArchived(
        isArchived: Boolean,
    )
}
