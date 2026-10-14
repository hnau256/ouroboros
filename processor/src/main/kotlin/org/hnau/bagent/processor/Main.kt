package org.hnau.bagent.processor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.hnau.bagent.processor.dto.TaskId
import org.hnau.commons.kotlin.KeyValue

fun main(): Unit = runBlocking {

    val tasksRepository: TasksRepository = TODO()
    val tasks = tasksRepository.getTasks()

    processTasksStates(
        scope = this,
        tasks = tasks,
    )

    awaitCancellation()
}

private fun processTasksStates(
    scope: CoroutineScope,
    tasks: StateFlow<List<KeyValue<TaskId, TaskInfo>>>,
) {
    tasks.handleTasksStates(
        scope = scope,
    ) { scope, state, repository ->
        state.foldRaw(
            ifArchived = {},
            ifWaitingForUser = {},
            ifWaitingForLLM = { waitingForLLM ->
                processTaskStateWaitingForLLM(
                    scope = scope,
                    repository = repository,
                    state = waitingForLLM,
                )
            },
            ifWaitingForTools = { waitingForTools ->
                processTaskStateWaitingForTools(
                    scope = scope,
                    repository = repository,
                    state = waitingForTools,
                )
            },
        )
    }
}