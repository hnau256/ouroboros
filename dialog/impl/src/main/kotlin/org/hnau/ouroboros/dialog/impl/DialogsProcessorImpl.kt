package org.hnau.ouroboros.dialog.impl

import arrow.core.NonEmptyList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.hnau.commons.gen.loggable.annotations.Loggable
import org.hnau.commons.kotlin.coroutines.runCatchingCancellable
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.coroutines.flow.state.derivedStateFlowOf
import org.hnau.ouroboros.dialog.api.DialogId
import org.hnau.ouroboros.dialog.api.DialogJson
import org.hnau.ouroboros.dialog.api.handler.DialogHandler
import org.hnau.ouroboros.dialog.api.message.DialogMessage
import org.hnau.ouroboros.dialog.api.processor.Dialog
import org.hnau.ouroboros.dialog.api.processor.DialogSnapshot
import org.hnau.ouroboros.dialog.api.processor.DialogsProcessor
import org.hnau.ouroboros.dialog.api.storage.DialogState
import org.hnau.ouroboros.dialog.api.storage.DialogStorage
import org.hnau.ouroboros.dialog.api.transport.DialogTransport
import org.hnau.ouroboros.dto.user.UserId

@Loggable
class DialogsProcessorImpl<D> private constructor(
    private val scope: CoroutineScope,
    private val userId: UserId,
    private val handler: DialogHandler<D>,
    private val transport: DialogTransport,
    private val storage: DialogStorage,
    private val maxIterations: Int,
    initialDialogs: Map<DialogId, DialogSnapshot<D>>,
) {

    private val processorsState: MutableStateFlow<Map<DialogId, DialogProcessor<D>>> = MutableStateFlow(emptyMap())

    private val appendMutex = Mutex()

    init {
        initialDialogs.forEach { (dialogId, dialog) ->
            createProcessor(
                dialogId = dialogId,
                dialog = dialog,
            )
        }
    }

    private val active: StateFlow<Map<DialogId, Dialog<D>>> = derivedStateFlowOf(scope) {
        processorsState.state.entries.associate { entry ->
            entry.key to entry.value.api
        }
    }

    val api: DialogsProcessor<D> = DialogsProcessor(
        active = active,
        startDialog = ::startDialog,
        appendMessage = ::appendMessage,
    )

    private suspend fun startDialog(
        state: D,
        initialMessages: NonEmptyList<DialogMessage>,
    ): DialogId {
        val dialogId = DialogId.new()
        val timestampedMessages = storage.createDialog(
            userId,
            dialogId,
            encodeState(state),
            initialMessages,
        )
        val lastMessage = timestampedMessages.last()
        if (!lastMessage.value.isActive()) {
            return dialogId
        }
        createProcessor(
            dialogId = dialogId,
            dialog = DialogSnapshot(
                state = state,
                lastMessage = lastMessage,
            ),
        )
        return dialogId
    }

    private suspend fun appendMessage(
        dialogId: DialogId,
        message: DialogMessage,
    ) {
        while (true) {
            if (processorsState.value[dialogId] != null) {
                processorsState.first { processors -> processors[dialogId] == null }
                continue
            }
            val appended = appendMutex.withLock {
                if (processorsState.value[dialogId] != null) {
                    return@withLock false
                }
                resumeInactiveDialog(
                    dialogId = dialogId,
                    message = message,
                )
                true
            }
            if (appended) {
                return
            }
        }
    }

    private suspend fun resumeInactiveDialog(
        dialogId: DialogId,
        message: DialogMessage,
    ) {
        val record = storage.readDialogRecord(
            userId,
            dialogId,
        ) ?: return
        val state = handler
            .decodeState(record.state)
            .getOrElse { error ->
                logger.e(error) {
                    "Failed to decode state of dialog ${dialogId.let(DialogId.stringMapper.reverse)}"
                }
                return
            }
        val timestampedMessage = storage.appendMessage(
            dialogId,
            message,
        )
        if (!timestampedMessage.value.isActive()) {
            return
        }
        createProcessor(
            dialogId = dialogId,
            dialog = DialogSnapshot(
                state = state,
                lastMessage = timestampedMessage,
            ),
        )
    }

    private fun createProcessor(
        dialogId: DialogId,
        dialog: DialogSnapshot<D>,
    ) {
        DialogProcessor(
            scope = scope,
            handler = handler,
            transport = transport,
            storage = storage.bind(dialogId),
            maxIterations = maxIterations,
            initialDialog = dialog,
            register = { processor ->
                processorsState.update { processors -> processors + (dialogId to processor) }
            },
            onCompleted = { completedProcessor, snapshot ->
                processorsState.update { processors ->
                    (processors[dialogId] === completedProcessor).foldBoolean(
                        ifTrue = { processors - dialogId },
                        ifFalse = { processors },
                    )
                }
                handler.onDialogCompleted(
                    dialogId,
                    snapshot,
                )
            },
        )
    }

    private fun encodeState(
        state: D,
    ): DialogState = DialogState(
        raw = DialogJson.encodeToJsonElement(handler.stateSerializer, state),
    )

    companion object {

        suspend fun <D> create(
            scope: CoroutineScope,
            userId: UserId,
            handler: DialogHandler<D>,
            transport: DialogTransport,
            storage: DialogStorage,
            maxIterations: Int = Int.MAX_VALUE,
        ): DialogsProcessor<D> {
            val records = storage.readDialogRecords(userId)
            val initial = records.entries.fold(
                initial = emptyMap<DialogId, DialogSnapshot<D>>(),
            ) { current, entry ->
                val dialogId = entry.key
                val record = entry.value
                val state = handler
                    .decodeState(record.state)
                    .getOrElse { error ->
                        logger.e(error) {
                            "Failed to decode state of dialog ${dialogId.let(DialogId.stringMapper.reverse)}"
                        }
                        return@fold current
                    }
                val lastMessage = record.lastMessage
                if (!lastMessage.value.isActive()) {
                    return@fold current
                }
                current + (
                    dialogId to DialogSnapshot(
                        state = state,
                        lastMessage = lastMessage,
                    )
                )
            }
            return DialogsProcessorImpl(
                scope = scope,
                userId = userId,
                handler = handler,
                transport = transport,
                storage = storage,
                maxIterations = maxIterations,
                initialDialogs = initial,
            ).api
        }
    }
}

private fun <D> DialogHandler<D>.decodeState(
    state: DialogState,
): Result<D> = runCatchingCancellable {
    DialogJson.decodeFromJsonElement(stateSerializer, state.raw)
}
