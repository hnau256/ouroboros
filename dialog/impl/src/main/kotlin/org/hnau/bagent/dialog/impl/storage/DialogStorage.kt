package org.hnau.bagent.dialog.impl.storage

import org.hnau.commons.kotlin.foldNullable
import arrow.core.toNonEmptyListOrNull
import arrow.core.NonEmptyList
import arrow.core.nonEmptyListOf
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.db.utils.WhileSubscribedCache
import org.hnau.bagent.db.utils.inTransaction
import org.hnau.bagent.dialog.impl.utils.DBDialogKey
import org.hnau.bagent.dialog.impl.utils.DBMessage
import org.hnau.bagent.dialog.impl.utils.DBToolState
import org.hnau.bagent.dialog.impl.utils.Timestamped
import org.hnau.bagent.dialog.impl.utils.fold
import org.hnau.bagent.dialog.impl.utils.map
import org.hnau.bagent.dialog.impl.utils.nextTimestamp
import org.hnau.bagent.dialog.impl.utils.readDialogMessages
import org.hnau.bagent.dialog.impl.utils.saveDialogMessage
import org.hnau.bagent.dialog.impl.utils.setDialogTerminated
import org.hnau.bagent.dialog.impl.utils.timestamped
import org.hnau.bagent.dialog.impl.utils.toolOrNull
import org.hnau.bagent.dialog.impl.utils.withToolState
import org.hnau.bagent.llm.api.message.RequestMessage
import org.hnau.bagent.llm.api.tool.ToolCallId
import org.hnau.commons.kotlin.foldBoolean

internal class DialogStorage(
    private val key: DBDialogKey,
    private val dbAccessor: DBAccessor,
    initialLastMessage: Timestamped<DBMessage>,
) {

    private val mutex = Mutex()

    private var current: Timestamped<DBMessage> = initialLastMessage

    private var toolStates: List<MutableStateFlow<DBToolState>> =
        initialLastMessage.value.createToolStates()

    val lastMessage: StateFlow<LastMessage>
        field = MutableStateFlow(initialLastMessage.toLastMessage(toolStates))

    val isTerminated: StateFlow<Boolean>
        field = MutableStateFlow(false)

    private val messagesCache: WhileSubscribedCache<NonEmptyList<Timestamped<DBMessage>>> = WhileSubscribedCache(
        mutex = mutex,
        load = {
            dbAccessor.withConnection { connection ->
                connection.readDialogMessages(key)
            }
        },
    )

    val messages: Flow<NonEmptyList<DBMessage>>
        get() = messagesCache
            .flow
            .map { messages -> messages.map(Timestamped<DBMessage>::value) }

    suspend fun addAssistantMessage(
        parts: NonEmptyList<DBMessage.Assistant.Part>,
    ) {
        update { lastMessage ->
            nonEmptyListOf(
                Timestamped(
                    timestamp = nextTimestamp(lastMessage.timestamp),
                    value = DBMessage.Assistant(parts),
                )
            )
        }
    }

    suspend fun setToolState(
        callId: ToolCallId,
        state: DBToolState,
    ) {
        update { lastMessage ->
            nonEmptyListOf(
                lastMessage.map { message -> message.withToolState(callId, state) },
            )
        }
    }

    suspend fun addUserInput(
        messages: NonEmptyList<RequestMessage>,
    ) {
        update { lastMessage ->
            messages
                .timestamped(after = lastMessage.timestamp)
                .map { message -> message.map(DBMessage::Request) }
        }
    }

    suspend fun terminate() {
        locked {
            dbAccessor.withConnection { connection ->
                connection.setDialogTerminated(key)
            }
            isTerminated.value = true
        }
    }

    private suspend fun locked(
        block: suspend () -> Unit,
    ) {
        withContext(NonCancellable) {
            mutex.withLock {
                block()
            }
        }
    }

    private suspend fun update(
        build: (Timestamped<DBMessage>) -> NonEmptyList<Timestamped<DBMessage>>,
    ) {
        locked {
            build(current).let { messages ->
                dbAccessor.withConnection { connection ->
                    connection.inTransaction {
                        messages.forEach { message ->
                            saveDialogMessage(
                                key = key,
                                message = message,
                            )
                        }
                    }
                }
                setCurrent(messages.last())
                messagesCache.updateIfLoadedLocked { cached ->
                    messages.fold(cached) { cached, message -> cached.upsert(message) }
                }
            }
        }
    }

    private fun setCurrent(
        newCurrent: Timestamped<DBMessage>,
    ) {
        (newCurrent.timestamp == current.timestamp).foldBoolean(
            ifTrue = {
                toolStates
                    .zip(newCurrent.value.toolParts())
                    .forEach { (state, tool) -> state.value = tool.state }
            },
            ifFalse = {
                toolStates = newCurrent.value.createToolStates()
                lastMessage.value = newCurrent.toLastMessage(toolStates)
            },
        )
        current = newCurrent
    }
}

private fun DBMessage.toolParts(): List<DBMessage.Assistant.Part.Tool> = fold(
    ifRequest = { emptyList() },
    ifAssistant = { parts -> parts.mapNotNull(DBMessage.Assistant.Part::toolOrNull) },
)

private fun DBMessage.createToolStates(): List<MutableStateFlow<DBToolState>> = toolParts()
    .map { tool -> MutableStateFlow(tool.state) }

private fun Timestamped<DBMessage>.toLastMessage(
    toolStates: List<StateFlow<DBToolState>>,
): LastMessage = LastMessage(
    timestamp = timestamp,
    value = value.fold(
        ifRequest = { LastMessage.Value.Request },
        ifAssistant = { parts ->
            parts
                .mapNotNull(DBMessage.Assistant.Part::toolOrNull)
                .zip(toolStates) { tool, state ->
                    StoredToolCall(
                        callId = tool.callId,
                        toolId = tool.id,
                        arguments = tool.arguments,
                        state = state,
                    )
                }
                .toNonEmptyListOrNull()
                .foldNullable(
                    ifNull = { LastMessage.Value.Answer },
                    ifNotNull = { calls -> LastMessage.Value.ToolCalls(calls) },
                )
        },
    ),
)

private fun NonEmptyList<Timestamped<DBMessage>>.upsert(
    message: Timestamped<DBMessage>,
): NonEmptyList<Timestamped<DBMessage>> = any { cached -> cached.timestamp == message.timestamp }.foldBoolean(
    ifTrue = {
        map { cached ->
            (cached.timestamp == message.timestamp).foldBoolean(
                ifTrue = { message },
                ifFalse = { cached },
            )
        }
    },
    ifFalse = { this + message },
)
