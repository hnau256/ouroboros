package org.hnau.bagent.ui.common

import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.task.TaskTitle
import org.hnau.remotestate.common.RemoteState

@Serializable
data class TaskState(
    val title: TaskTitle,
    val state: RemoteState<TaskStateState>
)