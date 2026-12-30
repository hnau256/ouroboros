package org.hnau.ouroboros.dialog.impl

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.ouroboros.dialog.api.handler.DialogHandler
import org.hnau.ouroboros.dialog.api.processor.Dialog
import org.hnau.ouroboros.dialog.api.processor.DialogSnapshot
import org.hnau.ouroboros.dialog.api.processor.DialogState
import org.hnau.ouroboros.dialog.api.transport.DialogTransport

internal class DialogProcessor<D>(
    private val scope: CoroutineScope,
    private val handler: DialogHandler<D>,
    private val transport: DialogTransport,
    private val storage: BoundDialogStorage,
    private val maxIterations: Int,
    initialDialog: DialogSnapshot<D>,
    register: (DialogProcessor<D>) -> Unit,
    private val onCompleted: suspend (
        processor: DialogProcessor<D>,
        snapshot: DialogSnapshot<D>,
    ) -> Unit,
) {

    private val state: MutableStateFlow<DialogState<D>> =
        DialogState(
            snapshot = initialDialog,
            status = DialogState.Status.Success,
        ).toMutableStateFlowAsInitial()

    val api: Dialog<D> = Dialog(
        state = state.asStateFlow(),
    )

    init {
        register(this)
        scope.launch {
            process()
        }
    }

    private suspend fun process() {
        while (true) {
            val retrySignal = CompletableDeferred<Unit>()
            val launchResult = DialogLaunch(
                handler = handler,
                transport = transport,
                storage = storage,
                maxIterations = maxIterations,
                readSnapshot = { state.value.snapshot },
                onSnapshot = { updatedSnapshot ->
                    state.value = DialogState(
                        snapshot = updatedSnapshot,
                        status = DialogState.Status.Success,
                    )
                },
            ).execute()
            val error = launchResult.exceptionOrNull()
            if (error != null) {
                state.value = DialogState(
                    snapshot = state.value.snapshot,
                    status = DialogState.Status.Error(
                        error = error,
                        retry = { retrySignal.complete(Unit) },
                    ),
                )
                retrySignal.await()
                state.value = DialogState(
                    snapshot = state.value.snapshot,
                    status = DialogState.Status.Success,
                )
                continue
            }
            onCompleted(
                this,
                state.value.snapshot,
            )
            return
        }
    }
}
