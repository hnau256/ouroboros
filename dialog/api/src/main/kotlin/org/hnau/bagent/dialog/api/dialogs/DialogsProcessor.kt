package org.hnau.bagent.dialog.api.dialogs

import arrow.core.NonEmptyList
import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.dialog.api.DialogId
import org.hnau.bagent.dialog.api.ActiveDialogProcessor
import org.hnau.bagent.dialog.api.message.RequestMessage
import org.hnau.commons.kotlin.KeyValue

interface DialogsProcessor<D> {

    val dialogs: StateFlow<List<KeyValue<DialogId, ActiveDialogProcessor<D>>>>

    suspend fun startNewDialog(
        description: D,
        initialMessages: NonEmptyList<RequestMessage>,
    ): DialogId
}