package org.hnau.bagent.llm

import kotlinx.coroutines.CoroutineScope
import org.hnau.bagent.processor.LLMProcessor
import org.hnau.bagent.processor.task.TaskRepository
import org.hnau.bagent.processor.task.TaskState

class LLMProcessorImpl : LLMProcessor {

    override fun process(
        scope: CoroutineScope,
        repository: TaskRepository,
        state: TaskState.WaitingForLLM,
    ) {
        //TODO: call koog and state.addLLMAnswer(...)
    }
}
