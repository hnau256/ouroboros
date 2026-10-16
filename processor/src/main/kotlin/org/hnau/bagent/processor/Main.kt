package org.hnau.bagent.processor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.hnau.bagent.processor.db.DBTasksRepository
import org.hnau.bagent.processor.db.utils.DBAccessor
import org.hnau.bagent.processor.db.utils.DBAdapter
import org.hnau.bagent.processor.db.utils.sqlite
import org.hnau.bagent.processor.task.TaskId
import org.hnau.bagent.processor.task.TaskInfo
import org.hnau.bagent.processor.task.TasksRepository
import org.hnau.bagent.processor.task.foldRaw
import org.hnau.bagent.processor.task.handleTasksStates
import org.hnau.bagent.processor.task.processTaskStateWaitingForLLM
import org.hnau.bagent.processor.task.processTaskStateWaitingForTools
import org.hnau.commons.kotlin.KeyValue
import java.io.File

fun main(): Unit = runBlocking {

    val dbAccessor = DBAccessor.create(
        DBAdapter.sqlite(File("db.sqlite")) //TODO
    )

    val tasksRepository: TasksRepository = DBTasksRepository.create(
        scope = this,
        dbAccessor = dbAccessor,
    )

    processTasksStates(
        scope = this,
        tasks = tasksRepository.tasks,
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