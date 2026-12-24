package org.hnau.ouroboros.dto.message

import kotlinx.serialization.Serializable

@Serializable
data class MessageToUserRecord(
    val message: MessageToUser,
    val isRead: Boolean,
)
