package org.hnau.bagent.processor.task

import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.commons.kotlin.KeyValue

interface TaskStorage {

    suspend fun saveMessage(message: KeyValue<Timestamp, TaskMessage>)

    suspend fun setArchived(isArchived: Boolean)
}
