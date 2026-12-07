package org.hnau.bagent.dialog.impl.storage

import arrow.core.NonEmptyList
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.db.utils.WhileSubscribedCache
import org.hnau.bagent.db.utils.inTransaction
import org.hnau.bagent.dialog.api.DialogId
import org.hnau.bagent.dialog.api.message.RequestMessage
import org.hnau.bagent.dialog.api.tool.ToolCallId
import org.hnau.bagent.dialog.impl.utils.DBMessage
import org.hnau.bagent.dialog.impl.utils.DBToolState
import org.hnau.bagent.dialog.impl.utils.assistantOrNull
import org.hnau.bagent.dialog.impl.utils.readDialogMessages
import org.hnau.bagent.dialog.impl.utils.saveDialogMessage
import org.hnau.bagent.dialog.impl.utils.withToolState

internal class DialogStorage<D>(
    private val id: DialogId,
    val description: D,
    private val dbAccessor: DBAccessor,
    initialLastMessage: IndexedValue<DBMessage>,
) {

    private val mutex = Mutex()

    val lastMessage: StateFlow<IndexedValue<DBMessage>>
        field = MutableStateFlow(initialLastMessage)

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
        update { lastMessage ->
            listOf(
                IndexedValue(
                    index = lastMessage.index + 1,
                    value = DBMessage.Assistant(parts),
                )
            )
        }
    }

    suspend fun updateToolProgress(
        callId: ToolCallId,
        state: DBToolState.InProgress,
    ) {
        update { lastMessage ->
            lastMessage
                .updateTool(callId, state)
                ?.let(::listOf)
        }
    }

    suspend fun completeToolCall(
        callId: ToolCallId,
        result: DBToolState,
    ) {
        update { lastMessage ->
            lastMessage
                .updateTool(callId, result)
                ?.let(::listOf)
        }
    }

    suspend fun addUserInput(
        afterIndex: Int,
        messages: NonEmptyList<RequestMessage>,
    ) {
        update { lastMessage ->
            lastMessage
                .takeIf { lastMessage.index == afterIndex }
                ?.let {
                    messages.mapIndexed { offset, message ->
                        IndexedValue(
                            index = afterIndex + 1 + offset,
                            value = DBMessage.Request(message),
                        )
                    }
                }
        }
    }

    private fun IndexedValue<DBMessage>.updateTool(
        callId: ToolCallId,
        state: DBToolState,
    ): IndexedValue<DBMessage>? = value
        .assistantOrNull()
        ?.withToolState(callId, state)
        ?.let { message -> IndexedValue(index, message) }

    private suspend fun update(
        build: (IndexedValue<DBMessage>) -> List<IndexedValue<DBMessage>>?,
    ) {
        withContext(NonCancellable) {
            mutex.withLock {
                val messages = build(lastMessage.value) ?: return@withLock
                dbAccessor.withConnection { connection ->
                    connection.inTransaction {
                        messages.forEach { (index, message) ->
                            saveDialogMessage(
                                id = id,
                                index = index,
                                message = message,
                            )
                        }
                    }
                }
                lastMessage.value = messages.lastOrNull() ?: lastMessage.value
                messagesCache.updateIfLoadedLocked { cached ->
                    messages.fold(cached) { cached, (index, message) ->
                        cached.upsert(index, message)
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
