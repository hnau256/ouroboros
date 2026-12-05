package org.hnau.bagent.dialog.impl

import arrow.core.Either
import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.db.utils.inTransaction
import org.hnau.bagent.dialog.api.ActiveDialogProcessor
import org.hnau.bagent.dialog.api.DialogId
import org.hnau.bagent.dialog.api.dialogs.DialogsProcessor
import org.hnau.bagent.dialog.api.llm.LLMAnswerPart
import org.hnau.bagent.dialog.api.llm.LLMMessage
import org.hnau.bagent.dialog.api.llm.ToolDescriptor
import org.hnau.bagent.dialog.api.message.RequestMessage
import org.hnau.bagent.dialog.api.tool.DialogTool
import org.hnau.bagent.dialog.api.tool.ToolId
import org.hnau.bagent.dialog.impl.utils.DBMessage
import org.hnau.bagent.dialog.impl.utils.DialogJson
import org.hnau.bagent.dialog.impl.utils.insertDialog
import org.hnau.bagent.dialog.impl.utils.readActiveDialogs
import org.hnau.bagent.dialog.impl.utils.readDialogMessages
import org.hnau.bagent.dialog.impl.utils.saveDialogMessage
import org.hnau.bagent.dialog.impl.utils.setDialogTerminated
import org.hnau.bagent.dialog.impl.utils.toToolsMap
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.kotlin.KeyValue

suspend fun <S> createDBDialogsProcessor(
    scope: CoroutineScope,
    dbAccessor: DBAccessor,
    stateSerializer: KSerializer<S>,
    llm: suspend (messages: List<LLMMessage>, tools: List<ToolDescriptor>) -> Either<MarkDown, NonEmptyList<LLMAnswerPart>>,
    getToolsForDialog: suspend (S) -> List<KeyValue<ToolId, DialogTool<S, *, *, *, *>>>,
    getIsDialogTerminatable: (S) -> Boolean,
): DialogsProcessor<S> {
    val processor = DBDialogsProcessor(
        scope = scope,
        dependencies = DBDialog.Dependencies(
            dbAccessor = dbAccessor,
            stateSerializer = stateSerializer,
            llm = llm,
            getToolsForDialog = getToolsForDialog,
            getIsDialogTerminatable = getIsDialogTerminatable,
        ),
    )
    processor.restore()
    return processor
}

private class DBDialogsProcessor<S>(
    private val scope: CoroutineScope,
    private val dependencies: DBDialog.Dependencies<S>,
) : DialogsProcessor<S> {

    private val mutex = Mutex()

    private val jobs: MutableMap<DialogId, Job> = mutableMapOf()

    override val dialogs: StateFlow<List<KeyValue<DialogId, ActiveDialogProcessor<S>>>>
        field = MutableStateFlow<List<KeyValue<DialogId, ActiveDialogProcessor<S>>>>(emptyList())

    suspend fun restore() {
        val restored = dependencies.dbAccessor.withConnection { connection ->
            connection
                .readActiveDialogs()
                .mapNotNull { (id, state) ->
                    connection
                        .readDialogMessages(id)
                        .toNonEmptyListOrNull()
                        ?.let { messages ->
                            Triple(
                                id,
                                DialogJson.decodeFromString(dependencies.stateSerializer, state),
                                messages,
                            )
                        }
                }
        }
        mutex.withLock {
            restored.forEach { (id, state, messages) ->
                launchLocked(id, state, messages)
            }
        }
    }

    override suspend fun startNewDialog(
        initialState: S,
        initialMessages: NonEmptyList<RequestMessage>,
    ): DialogId {
        val id = DialogId.new()
        val messages = initialMessages.map(DBMessage::Request)
        mutex.withLock {
            dependencies.dbAccessor.withConnection { connection ->
                connection.inTransaction {
                    insertDialog(
                        id = id,
                        state = DialogJson.encodeToString(dependencies.stateSerializer, initialState),
                    )
                    messages.forEachIndexed { index, message ->
                        saveDialogMessage(
                            id = id,
                            index = index,
                            message = message,
                        )
                    }
                }
            }
            launchLocked(id, initialState, messages)
        }
        return id
    }

    private suspend fun launchLocked(
        id: DialogId,
        state: S,
        messages: NonEmptyList<DBMessage>,
    ) {
        val dialog = DBDialog(
            id = id,
            initialState = state,
            initialMessages = messages,
            initialTools = dependencies.getToolsForDialog(state).toToolsMap(),
            dependencies = dependencies,
            terminateDialog = { terminate(id) },
        )
        jobs[id] = scope.launch { dialog.run() }
        dialogs.update { dialogs -> dialogs + KeyValue(id, dialog) }
    }

    private suspend fun terminate(
        id: DialogId,
    ) {
        mutex.withLock {
            val job = jobs.remove(id) ?: return@withLock
            dependencies.dbAccessor.withConnection { connection ->
                connection.setDialogTerminated(id)
            }
            dialogs.update { dialogs -> dialogs.filterNot { dialog -> dialog.key == id } }
            job.cancel()
        }
    }
}
