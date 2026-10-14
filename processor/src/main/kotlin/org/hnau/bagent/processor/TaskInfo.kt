package org.hnau.bagent.processor

import kotlinx.coroutines.flow.StateFlow

data class TaskInfo(
    val state: StateFlow<TaskState>,
    val repository: TaskRepository,
)