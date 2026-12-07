package org.hnau.bagent.dialog.impl.storage

import arrow.core.NonEmptyList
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
import org.hnau.bagent.dialog.api.message.RequestMessage
import org.hnau.bagent.dialog.api.tool.ToolCallId
import org.hnau.bagent.dialog.impl.utils.DBDialogKey
import org.hnau.bagent.dialog.impl.utils.DBMessage
import org.hnau.bagent.dialog.impl.utils.DBToolState
import org.hnau.bagent.dialog.impl.utils.TimedMessage
import org.hnau.bagent.dialog.impl.utils.assistantOrNull
import org.hnau.bagent.dialog.impl.utils.fold
import org.hnau.bagent.dialog.impl.utils.inProgressOrNull
import org.hnau.bagent.dialog.impl.utils.nextTimestamp
import org.hnau.bagent.dialog.impl.utils.readDialogMessages
import org.hnau.bagent.dialog.impl.utils.saveDialogMessage
import org.hnau.bagent.dialog.impl.utils.toolOrNull
import org.hnau.bagent.dialog.impl.utils.toolStateOrNull
import org.hnau.bagent.dialog.impl.utils.withToolState
import kotlin.time.Instant

internal class DialogStorage<D>(
    private val key: DBDialogKey,
    val description: D,
    private val dbAccessor: DBAccessor,
    initialLastMessage: TimedMessage,
) {

    private val mutex = Mutex()

    private var current: TimedMessage = initialLastMessage

    private var toolStates: Map<ToolCallId, MutableStateFlow<DBToolState>> =
        initialLastMessage.message.createToolStates()

    val lastMessage: StateFlow<LastMessage>
        field = MutableStateFlow(initialLastMessage.toLastMessage(toolStates))

    private val messagesCache: WhileSubscribedCache<List<TimedMessage>> = WhileSubscribedCache(
        mutex = mutex,
        load = {
            dbAccessor.withConnection { connection ->
                connection.readDialogMessages(key)
            }
        },
    )

    val messages: Flow<List<DBMessage>>
        get() = messagesCache
            .flow
            .map { messages -> messages.map(TimedMessage::message) }

    suspend fun addAssistantMessage(
        after: Instant,
        parts: NonEmptyList<DBMessage.Assistant.Part>,
    ) {
        update { lastMessage ->
            lastMessage
                .takeIf { lastMessage.timestamp == after }
                ?.let {
                    listOf(
                        TimedMessage(
                            timestamp = nextTimestamp(after),
                            message = DBMessage.Assistant(parts),
                        )
                    )
                }
        }
    }

    suspend fun setToolState(
        messageTimestamp: Instant,
        callId: ToolCallId,
        state: DBToolState,
    ) {
        update { lastMessage ->
            lastMessage
                .takeIf { lastMessage.timestamp == messageTimestamp }
                ?.message
                ?.toolStateOrNull(callId)
                ?.inProgressOrNull()
                ?.let { lastMessage.message.assistantOrNull() }
                ?.withToolState(callId, state)
                ?.let { message -> listOf(TimedMessage(messageTimestamp, message)) }
        }
    }

    suspend fun addUserInput(
        after: Instant,
        messages: NonEmptyList<RequestMessage>,
    ) {
        update { lastMessage ->
            lastMessage
                .takeIf { lastMessage.timestamp == after }
                ?.let {
                    messages.fold(emptyList<TimedMessage>()) { added, message ->
                        added + TimedMessage(
                            timestamp = nextTimestamp(added.lastOrNull()?.timestamp ?: after),
                            message = DBMessage.Request(message),
                        )
                    }
                }
        }
    }

    private suspend fun update(
        build: (TimedMessage) -> List<TimedMessage>?,
    ) {
        withContext(NonCancellable) {
            mutex.withLock {
                val messages = build(current) ?: return@withLock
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
                messages.lastOrNull()?.let(::setCurrent)
                messagesCache.updateIfLoadedLocked { cached ->
                    messages.fold(cached) { cached, message -> cached.upsert(message) }
                }
            }
        }
    }

    private fun setCurrent(
        newCurrent: TimedMessage,
    ) {
        when (newCurrent.timestamp == current.timestamp) {
            true -> newCurrent.message.toolParts().forEach { tool ->
                toolStates[tool.callId]?.value = tool.state
            }

            false -> {
                toolStates = newCurrent.message.createToolStates()
                lastMessage.value = newCurrent.toLastMessage(toolStates)
            }
        }
        current = newCurrent
    }
}

private fun DBMessage.toolParts(): List<DBMessage.Assistant.Part.Tool> = assistantOrNull()
    ?.parts
    ?.mapNotNull(DBMessage.Assistant.Part::toolOrNull)
    .orEmpty()

private fun DBMessage.createToolStates(): Map<ToolCallId, MutableStateFlow<DBToolState>> = toolParts()
    .associate { tool -> tool.callId to MutableStateFlow(tool.state) }

private fun TimedMessage.toLastMessage(
    toolStates: Map<ToolCallId, StateFlow<DBToolState>>,
): LastMessage = LastMessage(
    timestamp = timestamp,
    value = message.fold(
        ifRequest = { LastMessage.Value.Request },
        ifAssistant = { parts ->
            LastMessage.Value.Assistant(
                toolCalls = parts
                    .mapNotNull(DBMessage.Assistant.Part::toolOrNull)
                    .mapNotNull { tool ->
                        toolStates[tool.callId]?.let { state ->
                            StoredToolCall(
                                callId = tool.callId,
                                toolId = tool.id,
                                arguments = tool.arguments,
                                state = state,
                            )
                        }
                    },
            )
        },
    ),
)

private fun List<TimedMessage>.upsert(
    message: TimedMessage,
): List<TimedMessage> = when (any { cached -> cached.timestamp == message.timestamp }) {
    true -> map { cached -> message.takeIf { cached.timestamp == message.timestamp } ?: cached }
    false -> this + message
}
