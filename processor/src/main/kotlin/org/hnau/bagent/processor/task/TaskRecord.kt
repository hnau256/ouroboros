package org.hnau.bagent.processor.task

import org.hnau.bagent.processor.message.TaskMessage

data class TaskRecord(
    val id: TaskId,
    val isArchived: Boolean,
    val lastMessage: TaskMessage?,
)
