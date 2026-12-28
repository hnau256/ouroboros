package org.hnau.ouroboros.ui.client.model.status

data class StatusOpener(
    val openStatus: () -> Unit,
)
