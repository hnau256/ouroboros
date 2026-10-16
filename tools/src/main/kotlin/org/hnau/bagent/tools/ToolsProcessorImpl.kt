package org.hnau.bagent.tools

import kotlinx.coroutines.CoroutineScope
import org.hnau.bagent.processor.ToolsProcessor
import org.hnau.bagent.processor.task.TaskRepository
import org.hnau.bagent.processor.task.TaskState

class ToolsProcessorImpl : ToolsProcessor {

    override fun process(
        scope: CoroutineScope,
        repository: TaskRepository,
        state: TaskState.WaitingForTools,
    ) {
        //TODO: execute state.toolsToExecute and state.addToolsResults(...)
    }
}
