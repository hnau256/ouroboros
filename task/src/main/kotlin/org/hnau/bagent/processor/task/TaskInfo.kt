package org.hnau.bagent.processor.task

import kotlinx.coroutines.flow.StateFlow

data class TaskInfo(
    val state: StateFlow<TaskState>,
    val repository: TaskRepository,
)
