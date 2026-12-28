package org.hnau.ouroboros.ui.client.model.asyncs

data class AsyncsOpener(
    val openAsyncs: () -> Unit,
)
