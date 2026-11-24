package org.hnau.bagent.ui.common

import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.message.Message
import org.hnau.bagent.dto.task.TaskTitle

@Serializable
data class NewTask(
    val title: TaskTitle,
    val message: Message,
)
