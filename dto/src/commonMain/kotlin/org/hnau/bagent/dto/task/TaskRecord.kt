package org.hnau.bagent.dto.task

import org.hnau.bagent.dto.message.TaskMessage
import org.hnau.commons.kotlin.KeyValue

data class TaskRecord(
    val title: TaskTitle,
    val isArchived: Boolean,
    val lastMessage: KeyValue<Timestamp, TaskMessage>,
)
