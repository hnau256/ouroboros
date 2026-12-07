package org.hnau.bagent.dialog.impl.storage

import arrow.core.NonEmptyList
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.getOrElse
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.db.utils.WhileSubscribedCache
import org.hnau.bagent.db.utils.inTransaction
import org.hnau.bagent.dialog.api.DialogId
import org.hnau.bagent.dialog.api.message.RequestMessage
import org.hnau.bagent.dialog.api.tool.StateAccess
import org.hnau.bagent.dialog.api.tool.ToolCallId
import org.hnau.bagent.dialog.impl.utils.DBMessage
import org.hnau.bagent.dialog.impl.utils.DBToolState
import org.hnau.bagent.dialog.impl.utils.DialogJson
import org.hnau.bagent.dialog.impl.utils.assistantOrNull
import org.hnau.bagent.dialog.impl.utils.readDialogMessages
import org.hnau.bagent.dialog.impl.utils.saveDialogMessage
import org.hnau.bagent.dialog.impl.utils.updateDialogState
import org.hnau.bagent.dialog.impl.utils.withToolState

internal data class DialogRecord<S>(
    val state: S,
    val lastMessage: IndexedValue<DBMessage>,
)

internal class DialogStorage<S>(
    private val id: DialogId,
    private val dbAccessor: DBAccessor,
    private val stateSerializer: KSerializer<S>,
    initialRecord: DialogRecord<S>,
) {

    private val mutex = Mutex()

    private val stateQueue = Mutex()

    val record: StateFlow<DialogRecord<S>>
        field = MutableStateFlow(initialRecord)

    private val messagesCache: WhileSubscribedCache<List<DBMessage>> = WhileSubscribedCache(
        mutex = mutex,
        load = {
            dbAccessor.withConnection { connection ->
                connection.readDialogMessages(id)
            }
        },
    )

    val messages: Flow<List<DBMessage>>
        get() = messagesCache.flow

    suspend fun addAssistantMessage(
        parts: NonEmptyList<DBMessage.Assistant.Part>,
    ) {
        update { record ->
            Update(
                messages = listOf(
                    IndexedValue(
                        index = record.lastMessage.index + 1,
                        value = DBMessage.Assistant(parts),
                    )
                ),
            )
        }
    }

    suspend fun updateToolProgress(
        callId: ToolCallId,
        state: DBToolState.InProgress,
    ) {
        update { record ->
            record
                .updateTool(callId, state)
                ?.let { message -> Update(messages = listOf(message)) }
        }
    }

    suspend fun completeToolCall(
        callId: ToolCallId,
        result: DBToolState,
    ) {
        update { record ->
            record
                .updateTool(callId, result)
                ?.let { message -> Update(messages = listOf(message)) }
        }
    }

    val dialogState: StateAccess<S> = object : StateAccess<S> {

        override suspend fun <R> access(
            block: suspend (S) -> Pair<S, R>,
        ): R = stateQueue.withLock {
            val current = record.value.state
            val (newState, result) = block(current)
            if (newState != current) {
                update {
                    Update(
                        state = Some(newState),
                        messages = emptyList(),
                    )
                }
            }
            result
        }
    }

    suspend fun addUserInput(
        afterIndex: Int,
        messages: NonEmptyList<RequestMessage>,
    ) {
        update { record ->
            record
                .takeIf { record.lastMessage.index == afterIndex }
                ?.let {
                    Update(
                        messages = messages.mapIndexed { offset, message ->
                            IndexedValue(
                                index = afterIndex + 1 + offset,
                                value = DBMessage.Request(message),
                            )
                        },
                    )
                }
        }
    }

    private fun DialogRecord<S>.updateTool(
        callId: ToolCallId,
        state: DBToolState,
    ): IndexedValue<DBMessage.Assistant>? = lastMessage
        .value
        .assistantOrNull()
        ?.withToolState(callId, state)
        ?.let { message -> IndexedValue(lastMessage.index, message) }

    private class Update<S>(
        val state: Option<S> = None,
        val messages: List<IndexedValue<DBMessage>>,
    )

    private suspend fun update(
        build: (DialogRecord<S>) -> Update<S>?,
    ) {
        withContext(NonCancellable) {
            mutex.withLock {
                val current = record.value
                val update = build(current) ?: return@withLock
                dbAccessor.withConnection { connection ->
                    connection.inTransaction {
                        update.state.onSome { state ->
                            updateDialogState(
                                id = id,
                                state = DialogJson.encodeToString(stateSerializer, state),
                            )
                        }
                        update.messages.forEach { (index, message) ->
                            saveDialogMessage(
                                id = id,
                                index = index,
                                message = message,
                            )
                        }
                    }
                }
                record.value = DialogRecord(
                    state = update.state.getOrElse { current.state },
                    lastMessage = update.messages.lastOrNull() ?: current.lastMessage,
                )
                messagesCache.updateIfLoadedLocked { messages ->
                    update.messages.fold(messages) { messages, (index, message) ->
                        messages.upsert(index, message)
                    }
                }
            }
        }
    }
}

private fun <T> List<T>.upsert(
    index: Int,
    value: T,
): List<T> = when (index < size) {
    true -> mapIndexed { i, item -> if (i == index) value else item }
    false -> this + value
}
