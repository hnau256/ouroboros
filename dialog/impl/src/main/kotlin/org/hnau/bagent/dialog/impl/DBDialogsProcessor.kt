package org.hnau.bagent.dialog.impl

import arrow.core.Either
import arrow.core.NonEmptyList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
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
import org.hnau.bagent.dialog.api.tool.ToolDefinition
import org.hnau.bagent.dialog.api.tool.ToolId
import org.hnau.bagent.dialog.impl.storage.DialogRecord
import org.hnau.bagent.dialog.impl.storage.DialogStorage
import org.hnau.bagent.dialog.impl.utils.DBMessage
import org.hnau.bagent.dialog.impl.utils.DialogJson
import org.hnau.bagent.dialog.impl.utils.insertDialog
import org.hnau.bagent.dialog.impl.utils.readActiveDialogs
import org.hnau.bagent.dialog.impl.utils.readLastDialogMessage
import org.hnau.bagent.dialog.impl.utils.saveDialogMessage
import org.hnau.bagent.dialog.impl.utils.setDialogTerminated
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.createChild

suspend fun <S> createDBDialogsProcessor(
    scope: CoroutineScope,
    dbAccessor: DBAccessor,
    stateSerializer: KSerializer<S>,
    llm: suspend (messages: List<LLMMessage>, tools: List<ToolDescriptor>) -> Either<MarkDown, NonEmptyList<LLMAnswerPart>>,
    getToolsForDialog: suspend (S) -> List<KeyValue<ToolId, ToolDefinition<*, S, *, *, *, *>>>,
    getIsDialogTerminatable: (S) -> Boolean,
): DialogsProcessor<S> {
    val processor = DBDialogsProcessor(
        scope = scope,
        dependencies = DialogDependencies(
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
    private val dependencies: DialogDependencies<S>,
) : DialogsProcessor<S> {

    private val mutex = Mutex()

    private val dialogScopes: MutableMap<DialogId, CoroutineScope> = mutableMapOf()

    override val dialogs: StateFlow<List<KeyValue<DialogId, ActiveDialogProcessor<S>>>>
        field = MutableStateFlow<List<KeyValue<DialogId, ActiveDialogProcessor<S>>>>(emptyList())

    suspend fun restore() {
        val records = dependencies.dbAccessor.withConnection { connection ->
            connection
                .readActiveDialogs()
                .mapNotNull { (id, state) ->
                    connection
                        .readLastDialogMessage(id)
                        ?.let { lastMessage ->
                            KeyValue(
                                key = id,
                                value = DialogRecord(
                                    state = DialogJson.decodeFromString(dependencies.stateSerializer, state),
                                    lastMessage = lastMessage,
                                ),
                            )
                        }
                }
        }
        mutex.withLock {
            records.forEach { (id, record) ->
                launchLocked(id, record)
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
            launchLocked(
                id = id,
                record = DialogRecord(
                    state = initialState,
                    lastMessage = IndexedValue(messages.lastIndex, messages.last()),
                ),
            )
        }
        return id
    }

    private fun launchLocked(
        id: DialogId,
        record: DialogRecord<S>,
    ) {
        val dialogScope = scope.createChild()
        val dialog = DBDialog(
            scope = dialogScope,
            storage = DialogStorage(
                id = id,
                dbAccessor = dependencies.dbAccessor,
                stateSerializer = dependencies.stateSerializer,
                initialRecord = record,
            ),
            dependencies = dependencies,
            terminateDialog = { terminate(id) },
        )
        dialogScopes[id] = dialogScope
        dialogs.update { dialogs -> dialogs + KeyValue(id, dialog) }
    }

    private suspend fun terminate(
        id: DialogId,
    ) {
        mutex.withLock {
            val dialogScope = dialogScopes.remove(id) ?: return@withLock
            dependencies.dbAccessor.withConnection { connection ->
                connection.setDialogTerminated(id)
            }
            dialogs.update { dialogs -> dialogs.filterNot { dialog -> dialog.key == id } }
            dialogScope.cancel()
        }
    }
}
