package org.hnau.bagent.processor

import kotlinx.coroutines.coroutineScope
import org.hnau.bagent.processor.task.TasksRepository
import org.hnau.bagent.processor.task.foldRaw

suspend fun processTasks(
    tasksRepository: TasksRepository,
    llmProcessor: LLMProcessor,
    toolsProcessor: ToolsProcessor,
): Unit = coroutineScope {
    tasksRepository
        .tasks
        .handleTasksStates(scope = this) { scope, state, repository ->
            state.foldRaw(
                ifArchived = {},
                ifWaitingForUser = {},
                ifWaitingForLLM = { llmProcessor.process(scope, repository, it) },
                ifWaitingForTools = { toolsProcessor.process(scope, repository, it) },
            )
        }
        .collect {}
}
