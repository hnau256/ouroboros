package org.hnau.ouroboros.dialog.impl

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.ouroboros.dialog.api.DialogId
import org.hnau.ouroboros.dialog.api.handler.DialogHandler
import org.hnau.ouroboros.dialog.api.processor.Dialog
import org.hnau.ouroboros.dialog.api.processor.DialogSnapshot
import org.hnau.ouroboros.dialog.api.processor.DialogState
import org.hnau.ouroboros.dialog.api.storage.DialogStorage
import org.hnau.ouroboros.dialog.api.transport.DialogTransport

internal class DialogProcessor<D>(
    private val scope: CoroutineScope,
    private val dialogId: DialogId,
    private val handler: DialogHandler<D>,
    private val transport: DialogTransport,
    private val storage: DialogStorage,
    private val maxIterations: Int,
    initialDialog: DialogSnapshot<D>,
    register: (DialogProcessor<D>) -> Unit,
    private val onCompleted: suspend (DialogProcessor<D>) -> Unit,
) {

    private val state: MutableStateFlow<DialogState<D>> =
        DialogState.Success<D>(initialDialog).toMutableStateFlowAsInitial()

    val api: Dialog<D> = Dialog(
        state = state.asStateFlow(),
    )

    init {
        register(this)
        scope.launch {
            process(
                initialSnapshot = initialDialog,
            )
        }
    }

    private suspend fun process(
        initialSnapshot: DialogSnapshot<D>,
    ) {
        var snapshot = initialSnapshot
        while (true) {
            val retrySignal = CompletableDeferred<Unit>()
            val launchResult = DialogLaunch(
                dialogId = dialogId,
                handler = handler,
                transport = transport,
                storage = storage,
                maxIterations = maxIterations,
                initialSnapshot = snapshot,
                onSnapshot = { updatedSnapshot ->
                    snapshot = updatedSnapshot
                    state.value = DialogState.Success(updatedSnapshot)
                },
            ).execute()
            val completedSnapshot = launchResult.fold(
                ifLeft = { error ->
                    state.value = DialogState.Error(
                        error = error,
                        retry = { retrySignal.complete(Unit) },
                    )
                    null
                },
                ifRight = { completed -> completed },
            )
            if (completedSnapshot == null) {
                retrySignal.await()
                state.value = DialogState.Success(snapshot)
                continue
            }
            onCompleted(this)
            handler.onDialogCompleted(
                dialogId,
                completedSnapshot,
            )
            return
        }
    }
}
