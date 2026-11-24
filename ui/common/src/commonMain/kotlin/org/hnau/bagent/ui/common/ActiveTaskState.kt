package org.hnau.bagent.ui.common

import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.message.TaskMessage
import org.hnau.bagent.dto.task.Timestamp
import org.hnau.commons.kotlin.KeyValue
import org.hnau.remotestate.RemoteState

@Serializable
data class ActiveTaskState(
    val messages: RemoteState<List<KeyValue<Timestamp, TaskMessage>>>,
)