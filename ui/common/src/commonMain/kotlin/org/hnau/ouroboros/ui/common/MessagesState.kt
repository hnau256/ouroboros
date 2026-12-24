package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.remotestate.common.RemoteFunction
import org.hnau.remotestate.common.RemoteMap
import kotlin.time.Instant

@Serializable
data class MessagesState(
    val unreadMessages: RemoteMap<Instant, MarkDown>,
    val sendMessage: RemoteFunction<String, Unit>,
    val markAllAsRead: RemoteFunction<Unit, Unit>,
)
