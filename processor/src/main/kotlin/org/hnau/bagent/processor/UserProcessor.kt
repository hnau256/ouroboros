package org.hnau.bagent.processor

import arrow.core.NonEmptyList
import arrow.core.nonEmptyListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.hnau.bagent.db.UserStorage
import org.hnau.bagent.dialog.api.ActiveDialogProcessor
import org.hnau.bagent.dto.dialog.UserDialog
import org.hnau.bagent.dto.dialog.fold
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.llm.api.message.Message
import org.hnau.bagent.llm.api.message.RequestMessage
import org.hnau.bagent.llm.api.message.RequestRole
import org.hnau.bagent.memory.api.MemoryEdit
import org.hnau.bagent.memory.api.MemoryStorage
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import kotlin.uuid.Uuid

class UserProcessor internal constructor(
    scope: CoroutineScope,
    private val storage: UserStorage,
    val dialogs: StateFlow<Map<UserDialog, ActiveDialogProcessor>>,
    private val startNewDialog: suspend (description: UserDialog, initialMessages: NonEmptyList<RequestMessage>) -> Unit,
    val memory: MemoryStorage,
    private val strings: UsersProcessor.Strings,
) {

    val llmConnectionConfig: StateFlow<LLMConnectionConfig?>
        get() = storage.llmConnectionConfig

    init {
        scope.keepMainCircleAlive()
    }

    suspend fun setLLMConnectionConfig(
        config: LLMConnectionConfig?,
    ) {
        storage.setLLMConnectionConfig(config)
    }

    private fun CoroutineScope.keepMainCircleAlive() {
        val hasMainCircle = dialogs.mapState(this) { dialogs ->
            dialogs.keys.any { dialog -> dialog.fold(ifMainCircle = { true }) }
        }
        launch {
            while (true) {
                hasMainCircle.first { hasMainCircle -> !hasMainCircle }
                val records = memory.getRecordsWithNew()
                startNewDialog(
                    UserDialog.MainCircle(uuid = Uuid.random()),
                    nonEmptyListOf(
                        systemMessage(strings.mainCircleSystemPrompt),
                        systemMessage(strings.mainCircleMemory(records.old, records.new)),
                    ),
                )
                memory.edit(records.new.map { record -> MemoryEdit.MarkOld(record.timestamp) })
                hasMainCircle.first { hasMainCircle -> hasMainCircle }
            }
        }
    }
}

private fun systemMessage(
    text: String,
): RequestMessage = RequestMessage(
    parts = nonEmptyListOf(Message(text)),
    role = RequestRole.System,
)
