package org.hnau.bagent.dialog.impl

import arrow.core.Either
import arrow.core.NonEmptyList
import arrow.core.left
import arrow.core.right
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.KSerializer
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.db.utils.inTransaction
import org.hnau.bagent.dialog.api.ActiveDialogProcessor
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
import org.hnau.bagent.dialog.impl.utils.combineAll
import org.hnau.bagent.dialog.impl.utils.insertDialog
import org.hnau.bagent.dialog.impl.utils.map
import org.hnau.bagent.dialog.impl.utils.readActiveDialogs
import org.hnau.bagent.dialog.impl.utils.saveDialogMessage
import org.hnau.bagent.dialog.impl.utils.timestamped
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapListReusable
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.foldNullable

suspend fun <D> createDBDialogsProcessor(
    scope: CoroutineScope,
    dbAccessor: DBAccessor,
    descriptionSerializer: KSerializer<D>,
    llm: suspend (messages: List<LLMMessage>, tools: List<ToolDescriptor>) -> Either<MarkDown, NonEmptyList<LLMAnswerPart>>,
    getToolsForDialog: suspend (D) -> List<KeyValue<ToolId, ToolDefinition<*, *, *, *, *>>>,
): DialogsProcessor<D> {
    val dependencies = DialogDependencies(
        dbAccessor = dbAccessor,
        descriptionSerializer = descriptionSerializer,
        llm = llm,
        getToolsForDialog = getToolsForDialog,
    )
    val storages = dbAccessor
        .withConnection { connection -> connection.readActiveDialogs() }
        .map { row ->
            DialogStorage(
                key = row.key,
                description = DialogJson.decodeFromString(descriptionSerializer, row.description),
                dbAccessor = dbAccessor,
                initialLastMessage = row.lastMessage,
            )
        }
    return DBDialogsProcessor(
        scope = scope,
        dependencies = dependencies,
        initialStorages = storages,
    )
}

private class DBDialogsProcessor<D>(
    scope: CoroutineScope,
    private val dependencies: DialogDependencies<D>,
    initialStorages: List<DialogStorage<D>>,
) : DialogsProcessor<D> {

    private val storages: MutableStateFlow<List<DialogStorage<D>>> =
        MutableStateFlow(initialStorages)

    override val dialogs: StateFlow<List<KeyValue<D, ActiveDialogProcessor>>> = storages
        .flatMapWithScope(scope) { scope, storages ->
            storages
                .map { storage ->
                    storage
                        .isTerminated
                        .mapState(scope) { isTerminated ->
                            isTerminated.foldBoolean(
                                ifTrue = { null },
                                ifFalse = { storage },
                            )
                        }
                }
                .combineAll(scope)
        }
        .mapState(scope) { storages -> storages.filterNotNull() }
        .mapListReusable(
            scope = scope,
            extractKey = DialogStorage<D>::description,
        ) { scope, storage ->
            KeyValue<D, ActiveDialogProcessor>(
                key = storage.description,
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
    ): Either<DialogsProcessor.DialogAlreadyExists, Unit> {
        val messages = initialMessages
            .timestamped(after = null)
            .map { message -> message.map(DBMessage::Request) }
        val key = dependencies.dbAccessor.withConnection { connection ->
            connection.inTransaction {
                insertDialog(
                    description = DialogJson.encodeToString(dependencies.descriptionSerializer, description),
                ).foldNullable(
                    ifNull = { null },
                    ifNotNull = { key ->
                        messages.forEach { message ->
                            saveDialogMessage(
                                key = key,
                                message = message,
                            )
                        }
                        key
                    },
                )
            }
        }
        return key.foldNullable(
            ifNull = { DialogsProcessor.DialogAlreadyExists.left() },
            ifNotNull = { key ->
                val storage = DialogStorage(
                    key = key,
                    description = description,
                    dbAccessor = dependencies.dbAccessor,
                    initialLastMessage = messages.last(),
                )
                storages.update { storages -> storages + storage }
                Unit.right()
            },
        )
    }
}
