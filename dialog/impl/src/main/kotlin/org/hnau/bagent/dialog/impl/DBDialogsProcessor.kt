package org.hnau.bagent.dialog.impl

import arrow.core.Either
import arrow.core.NonEmptyList
import arrow.core.flatMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.KSerializer
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.db.utils.inTransaction
import org.hnau.bagent.dialog.api.ActiveDialogProcessor
import org.hnau.bagent.dialog.api.dialogs.DialogsProcessor
import org.hnau.bagent.dialog.api.tool.ToolDefinition
import org.hnau.bagent.dialog.impl.storage.DialogStorage
import org.hnau.bagent.dialog.impl.utils.DBMessage
import org.hnau.bagent.dialog.impl.utils.DialogJson
import org.hnau.bagent.dialog.impl.utils.combineAll
import org.hnau.bagent.dialog.impl.utils.insertDialog
import org.hnau.bagent.dialog.impl.utils.map
import org.hnau.bagent.dialog.impl.utils.readActiveDialogs
import org.hnau.bagent.dialog.impl.utils.saveDialogMessage
import org.hnau.bagent.dialog.impl.utils.timestamped
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.llm.api.LLM
import org.hnau.bagent.llm.api.message.RequestMessage
import org.hnau.bagent.llm.api.tool.ToolId
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapListReusable
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.foldBoolean

suspend fun <D> createDBDialogsProcessor(
    scope: CoroutineScope,
    dbAccessor: DBAccessor,
    descriptionSerializer: KSerializer<D>,
    llm: LLM,
    getLLMConnectionConfig: suspend (D) -> Either<MarkDown, LLMConnectionConfig>,
    getToolsForDialog: suspend (D) -> Map<ToolId, ToolDefinition<*, *, *, *, *>>,
): DialogsProcessor<D> {

    val environment = DialogEnvironment(
        dbAccessor = dbAccessor,
        descriptionSerializer = descriptionSerializer,
        llm = llm,
        getLLMConnectionConfig = getLLMConnectionConfig,
        getToolsForDialog = getToolsForDialog,
    )

    val storages = dbAccessor
        .withConnection { connection -> connection.readActiveDialogs() }
        .map { row ->
            KeyValue(
                key = DialogJson.decodeFromString(descriptionSerializer, row.description),
                value = DialogStorage(
                    key = row.key,
                    dbAccessor = dbAccessor,
                    initialLastMessage = row.lastMessage,
                ),
            )
        }

    return DBDialogsProcessor(
        scope = scope,
        environment = environment,
        initialStorages = storages,
    )
}

private class DBDialogsProcessor<D>(
    scope: CoroutineScope,
    private val environment: DialogEnvironment<D>,
    initialStorages: List<KeyValue<D, DialogStorage>>,
) : DialogsProcessor<D> {

    private val storages: MutableStateFlow<List<KeyValue<D, DialogStorage>>> =
        MutableStateFlow(initialStorages)

    override val dialogs: StateFlow<Map<D, ActiveDialogProcessor>> = storages
        .flatMapWithScope(scope) { scope, storages ->
            storages
                .map { storage ->
                    storage
                        .value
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
            extractKey = KeyValue<D, DialogStorage>::key,
        ) { scope, (description, storage) ->
            KeyValue<D, ActiveDialogProcessor>(
                key = description,
                value = DBDialog(
                    scope = scope,
                    storage = storage,
                    llm = { messages, tools ->
                        environment
                            .getLLMConnectionConfig(description)
                            .flatMap { config ->
                                environment.llm.request(
                                    config = config,
                                    messages = messages,
                                    tools = tools,
                                )
                            }
                    },
                    loadTools = { environment.getToolsForDialog(description) },
                ),
            )
        }
        .mapState(scope) { dialogs -> dialogs.associate { (description, dialog) -> description to dialog } }

    override suspend fun startNewDialog(
        description: D,
        initialMessages: NonEmptyList<RequestMessage>,
    ) {

        val messages = initialMessages
            .timestamped(after = null)
            .map { message -> message.map(DBMessage::Request) }

        val key = environment
            .dbAccessor
            .withConnection { connection ->
                connection.inTransaction {
                    val key = insertDialog(
                        description = DialogJson.encodeToString(
                            environment.descriptionSerializer,
                            description
                        ),
                    )
                    messages.forEach { message ->
                        saveDialogMessage(
                            key = key,
                            message = message,
                        )
                    }
                    key
                }
            }

        val storage = KeyValue(
            key = description,
            value = DialogStorage(
                key = key,
                dbAccessor = environment.dbAccessor,
                initialLastMessage = messages.last(),
            ),
        )

        storages.update { storages ->
            storages + storage
        }
    }
}
