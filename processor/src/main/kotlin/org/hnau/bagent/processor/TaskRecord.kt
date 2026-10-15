package org.hnau.bagent.processor

import org.hnau.bagent.processor.dto.TaskId
import org.hnau.bagent.processor.dto.TaskMessage

data class TaskRecord(
    val id: TaskId,
    val isArchived: Boolean,
    val lastMessage: TaskMessage?,
)
