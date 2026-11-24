package org.hnau.bagent.ui.common

import kotlinx.serialization.Serializable
import org.hnau.remotestate.RemoteState

@Serializable
data class TaskState(
    val title: String,
    val state: RemoteState<TaskStateState>
)