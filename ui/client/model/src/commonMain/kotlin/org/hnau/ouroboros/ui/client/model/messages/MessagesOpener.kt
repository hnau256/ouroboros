package org.hnau.ouroboros.ui.client.model.messages

data class MessagesOpener(
    val openMessages: () -> Unit,
)