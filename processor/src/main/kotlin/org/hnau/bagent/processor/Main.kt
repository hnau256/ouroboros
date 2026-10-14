package org.hnau.bagent.processor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.hnau.bagent.processor.db.getTasks
import org.hnau.bagent.processor.db.utils.DBAccessor
import org.hnau.bagent.processor.db.utils.DBAdapter
import org.hnau.bagent.processor.db.utils.migrate
import org.hnau.bagent.processor.db.utils.sqlite
import org.hnau.bagent.processor.dto.TaskId
import org.hnau.commons.kotlin.KeyValue
import java.io.File

fun main(): Unit = runBlocking {

    val dbAccessor = DBAccessor.create(
        DBAdapter
            .sqlite(File("db.sqlite")) //TODO
            .apply { migrate() }
    )

    val tasks: StateFlow<List<KeyValue<TaskId, TaskInfo>>> =
        dbAccessor.getTasks()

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