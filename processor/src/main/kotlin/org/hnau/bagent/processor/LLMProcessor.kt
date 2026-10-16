package org.hnau.bagent.processor

import kotlinx.coroutines.CoroutineScope
import org.hnau.bagent.processor.task.TaskRepository
import org.hnau.bagent.processor.task.TaskState

interface LLMProcessor {

    fun process(
        scope: CoroutineScope,
        repository: TaskRepository,
        state: TaskState.WaitingForLLM,
    )
}
