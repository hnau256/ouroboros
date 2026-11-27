package org.hnau.bagent.ui.common

import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.task.TaskId
import org.hnau.commons.kotlin.KeyValue
import org.hnau.remotestate.common.RemoteFunction
import org.hnau.remotestate.common.RemoteState

@Serializable
data class TasksState(
    val tasks: RemoteState<Map<TaskId, TaskState>>,
    val active: RemoteState<KeyValue<TaskId, ActiveTaskState>?>,
    val setActive: RemoteFunction<TaskId?, Unit>,
    val createTask: RemoteFunction<NewTask, TaskId>,
)