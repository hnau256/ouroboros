package org.hnau.bagent.ui.common

import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.message.TaskMessage
import org.hnau.bagent.dto.task.Timestamp
import org.hnau.remotestate.common.RemoteMap

@Serializable
data class ActiveTaskState(
    val messages: RemoteMap<Timestamp, TaskMessage>,
)