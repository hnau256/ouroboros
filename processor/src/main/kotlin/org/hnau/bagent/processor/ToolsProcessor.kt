package org.hnau.bagent.processor

import kotlinx.coroutines.CoroutineScope
import org.hnau.bagent.processor.task.TaskRepository
import org.hnau.bagent.processor.task.TaskState

interface ToolsProcessor {

    fun process(
        scope: CoroutineScope,
        repository: TaskRepository,
        state: TaskState.WaitingForTools,
    )
}
