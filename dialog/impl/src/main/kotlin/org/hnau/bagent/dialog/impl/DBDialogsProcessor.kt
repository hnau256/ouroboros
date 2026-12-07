package org.hnau.bagent.dialog.impl

import arrow.core.Either
import arrow.core.NonEmptyList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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
import org.hnau.bagent.dialog.impl.storage.DialogStorage
import org.hnau.bagent.dialog.impl.utils.DBMessage
import org.hnau.bagent.dialog.impl.utils.DialogJson
import org.hnau.bagent.dialog.impl.utils.insertDialog
import org.hnau.bagent.dialog.impl.utils.readAllDialogs
import org.hnau.bagent.dialog.impl.utils.saveDialogMessage
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapListReusable
import org.hnau.commons.kotlin.coroutines.flow.state.mapState

suspend fun <D> createDBDialogsProcessor(
    scope: CoroutineScope,
    dbAccessor: DBAccessor,
    descriptionSerializer: KSerializer<D>,
    llm: suspend (messages: List<LLMMessage>, tools: List<ToolDescriptor>) -> Either<MarkDown, NonEmptyList<LLMAnswerPart>>,
    getToolsForDialog: suspend (D) -> List<KeyValue<ToolId, ToolDefinition<*, *, *, *, *>>>,
    isDialogTerminated: (D) -> StateFlow<Boolean>,
): DialogsProcessor<D> {
    val dependencies = DialogDependencies(
        dbAccessor = dbAccessor,
        descriptionSerializer = descriptionSerializer,
        llm = llm,
        getToolsForDialog = getToolsForDialog,
    )
    val storages = dbAccessor
        .withConnection { connection -> connection.readAllDialogs() }
        .map { row ->
            dependencies.createStorage(
                id = row.id,
                description = DialogJson.decodeFromString(descriptionSerializer, row.description),
                lastMessage = row.lastMessage,
            )
        }
    return DBDialogsProcessor(
        scope = scope,
        dependencies = dependencies,
        isDialogTerminated = isDialogTerminated,
        initialStorages = storages,
    )
}

private class DBDialogsProcessor<D>(
    scope: CoroutineScope,
    private val dependencies: DialogDependencies<D>,
    isDialogTerminated: (D) -> StateFlow<Boolean>,
    initialStorages: List<KeyValue<DialogId, DialogStorage<D>>>,
) : DialogsProcessor<D> {

    private val storages: MutableStateFlow<List<KeyValue<DialogId, DialogStorage<D>>>> =
        MutableStateFlow(initialStorages)

    override val dialogs: StateFlow<List<KeyValue<DialogId, ActiveDialogProcessor<D>>>> = storages
        .flatMapWithScope(scope) { scope, storages ->
            storages
                .map { storage ->
                    isDialogTerminated(storage.value.description)
                        .mapState(scope) { isTerminated ->
                            storage.takeIf { !isTerminated }
                        }
                }
                .combineAll(scope)
        }
        .mapState(scope) { storages -> storages.filterNotNull() }
        .mapListReusable(
            scope = scope,
            extractKey = KeyValue<DialogId, DialogStorage<D>>::key,
        ) { scope, (id, storage) ->
            KeyValue<DialogId, ActiveDialogProcessor<D>>(
                key = id,
                value = DBDialog(
                    scope = scope,
                    storage = storage,
                    dependencies = dependencies,
                ),
            )
        }

    override suspend fun startNewDialog(
        description: D,
        initialMessages: NonEmptyList<RequestMessage>,
    ): DialogId {
        val id = DialogId.new()
        val messages = initialMessages.map(DBMessage::Request)
        dependencies.dbAccessor.withConnection { connection ->
            connection.inTransaction {
                insertDialog(
                    id = id,
                    description = DialogJson.encodeToString(dependencies.descriptionSerializer, description),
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
        val storage = dependencies.createStorage(
            id = id,
            description = description,
            lastMessage = IndexedValue(messages.lastIndex, messages.last()),
        )
        storages.update { storages -> storages + storage }
        return id
    }
}

private fun <D> DialogDependencies<D>.createStorage(
    id: DialogId,
    description: D,
    lastMessage: IndexedValue<DBMessage>,
): KeyValue<DialogId, DialogStorage<D>> = KeyValue(
    key = id,
    value = DialogStorage(
        id = id,
        description = description,
        dbAccessor = dbAccessor,
        initialLastMessage = lastMessage,
    ),
)

private inline fun <reified T> List<StateFlow<T>>.combineAll(
    scope: CoroutineScope,
): StateFlow<List<T>> = combine(this) { values -> values.toList() }.stateIn(
    scope = scope,
    started = SharingStarted.Eagerly,
    initialValue = map(StateFlow<T>::value),
)
