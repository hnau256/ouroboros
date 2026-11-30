package org.hnau.bagent.ui.server.presenter

import arrow.core.nonEmptyListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.hnau.bagent.db.TaskStorage
import org.hnau.bagent.db.TasksStorage
import org.hnau.bagent.dto.message.RequestRole
import org.hnau.bagent.dto.message.TaskMessage
import org.hnau.bagent.dto.task.TaskId
import org.hnau.bagent.dto.task.Timestamp
import org.hnau.bagent.ui.common.ActiveTaskState
import org.hnau.bagent.ui.common.NewTask
import org.hnau.bagent.ui.common.TasksState
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.combineState
import org.hnau.commons.kotlin.coroutines.flow.state.mapListReusable
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.remotestate.common.toRemoteMap
import org.hnau.remotestate.common.toRemoteState

class TasksPresenter(
    scope: CoroutineScope,
    private val tasksStorage: TasksStorage,
) {

    private val activeTaskId: MutableStateFlow<TaskId?> = MutableStateFlow(null)

    private val activeTask: StateFlow<TaskStorage?> = combineState(
        scope = scope,
        first = activeTaskId,
        second = tasksStorage.tasks,
    ) { activeTaskIdOrNull, tasks ->
        activeTaskIdOrNull?.let { activeTaskId ->
            tasks.firstOrNull { task -> task.taskId == activeTaskId }
        }
    }

    val state: TasksState = TasksState(
        tasks = tasksStorage
            .tasks
            .mapListReusable(
                scope = scope,
                extractKey = TaskStorage::taskId,
            ) { scope, task ->
                KeyValue(
                    key = task.taskId,
                    value = TaskPresenter(
                        scope = scope,
                        task = task,
                    ).state,
                )
            }
            .mapState(scope) { tasks ->
                tasks.associate { (taskId, taskState) -> taskId to taskState }
            }
            .toRemoteState(),
        active = activeTask
            .mapWithScope(scope) { scope, activeTaskOrNull ->
                activeTaskOrNull?.let { task ->
                    KeyValue(
                        key = task.taskId,
                        value = ActiveTaskState(
                            messages = task
                                .readMessages()
                                .map { messages -> messages.associate { (timestamp, message) -> timestamp to message } }
                                .stateIn(
                                    scope = scope,
                                    started = SharingStarted.Eagerly,
                                    initialValue = emptyMap(),
                                )
                                .toRemoteMap(),
                        ),
                    )
                }
            }
            .toRemoteState(),
        setActive = { taskId -> activeTaskId.value = taskId },
        createTask = ::createTask,
    )

    private suspend fun createTask(
        newTask: NewTask,
    ): TaskId {
        val taskId = tasksStorage.createTask(
            title = newTask.title,
            initialMessages = nonEmptyListOf(
                KeyValue(
                    key = Timestamp.now(),
                    value = TaskMessage.Request(
                        parts = nonEmptyListOf(newTask.message),
                        role = RequestRole.User,
                    ),
                ),
            ),
        )
        activeTaskId.value = taskId
        return taskId
    }
}
