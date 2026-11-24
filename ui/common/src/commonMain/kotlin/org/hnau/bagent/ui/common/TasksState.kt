package org.hnau.bagent.ui.common

import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.task.TaskId
import org.hnau.commons.kotlin.KeyValue
import org.hnau.remotestate.RemoteFunction
import org.hnau.remotestate.RemoteState

@Serializable
data class TasksState(
    val tasks: RemoteState<Map<TaskId, TaskState>>,
    val active: RemoteState<KeyValue<TaskId, ActiveTaskState>?>,
    val setActive: RemoteFunction<TaskId?, Unit>,
    val createTask: RemoteFunction<NewTask, TaskId>,
)