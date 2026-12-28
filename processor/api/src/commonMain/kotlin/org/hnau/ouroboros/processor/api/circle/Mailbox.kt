package org.hnau.ouroboros.processor.api.circle

import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.kotlin.Timestamped
import org.hnau.ouroboros.processor.api.attention.Attention
import org.hnau.ouroboros.processor.api.message.MessageToUser
import kotlin.time.Instant

data class Mailbox(
    val messages: StateFlow<List<Timestamped<MessageToUser>>>,
    val attentions: StateFlow<Map<Instant, Attention.Message>>,
    val markAllAsRead: suspend () -> Unit,
    val send: suspend (MessageToUser) -> Unit,
) {

    companion object
}
