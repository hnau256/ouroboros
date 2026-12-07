package org.hnau.bagent.app.utils.tasks

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.hnau.bagent.db.TaskStorage
import org.hnau.bagent.db.UserStorage
import org.hnau.bagent.db.UsersStorage
import org.hnau.bagent.db.toTaskState
import org.hnau.bagent.dto.task.TaskState
import org.hnau.bagent.i18n.Strings
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapListReusable
import org.hnau.commons.kotlin.coroutines.flow.state.mapState

@Pipe
interface HandleTasksDependencies {

    val strings: Strings

    val usersStorage: UsersStorage
}

internal fun handleTasks(
    scope: CoroutineScope,
    dependencies: HandleTasksDependencies,
) {

    dependencies
        .usersStorage
        .users
        .mapListReusable(
            scope = scope,
            extractKey = UserStorage::userId,
        ) { scope, user ->
            user
                .tasks
                .tasks
                .mapListReusable(
                    scope = scope,
                    extractKey = TaskStorage::taskId,
                ) { scope, task ->
                    scope.observeTask(
                        task = task,
                        user = user,
                        strings = dependencies.strings,
                    )
                }
        }
}

private fun CoroutineScope.observeTask(
    task: TaskStorage,
    user: UserStorage,
    strings: Strings,
) {
    val state = task
        .record
        .mapState(this) { record ->
            record.toTaskState(
                taskMediator = task,
            )
        }
    launch {
        state.collectLatest { taskState ->
            handleTaskState(
                task = task,
                user = user,
                strings = strings,
                state = taskState,
            )
        }
    }
}

private suspend fun handleTaskState(
    task: TaskStorage,
    user: UserStorage,
    strings: Strings,
    state: TaskState,
) {
    when (state) {
        is TaskState.LLM -> Unit
        is TaskState.Tools -> TODO()
        is TaskState.User -> Unit
        TaskState.Archived -> Unit
    }
}
