package org.hnau.bagent.dialog.api.dialogs

import arrow.core.NonEmptyList
import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.dialog.api.ActiveDialogProcessor
import org.hnau.bagent.llm.api.message.RequestMessage

interface DialogsProcessor<D> {

    val dialogs: StateFlow<Map<D, ActiveDialogProcessor>>

    suspend fun startNewDialog(
        description: D,
        initialMessages: NonEmptyList<RequestMessage>,
    )
}
