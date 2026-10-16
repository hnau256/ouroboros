package org.hnau.bagent.processor.task

import org.hnau.bagent.processor.message.TaskMessage
import org.hnau.commons.kotlin.KeyValue

data class TaskRecord(
    val isArchived: Boolean,
    val lastMessage: KeyValue<Timestamp, TaskMessage>,
)
