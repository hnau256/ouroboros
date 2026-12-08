package org.hnau.bagent.processor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.hnau.bagent.db.UserStorage
import org.hnau.bagent.dialog.api.ActiveDialogProcessor
import org.hnau.bagent.dialog.api.DialogTools
import org.hnau.bagent.dialog.impl.createDialog
import org.hnau.bagent.dto.dialog.UserDialog
import org.hnau.bagent.dto.dialog.fold
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.memory.api.MemoryStorage
import org.hnau.commons.kotlin.coroutines.flow.state.mapState

class UserProcessor internal constructor(
    scope: CoroutineScope,
    private val storage: UserStorage,
    val memory: MemoryStorage,
    private val strings: UsersProcessor.Strings,
) {

    private val dialogsState = MutableStateFlow<Map<UserDialog, ActiveDialogProcessor>>(emptyMap())

    val dialogs: StateFlow<Map<UserDialog, ActiveDialogProcessor>> = dialogsState.asStateFlow()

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
                runMainCircleIteration(
                    hasMainCircle = hasMainCircle,
                    memory = memory,
                    startNewDialog = ::startNewDialog,
                    strings = strings,
                )
            }
        }
    }

    private suspend fun startNewDialog(
        description: UserDialog,
        systemPrompts: List<String>,
        tools: DialogTools,
    ) {
        val dialog = createDialog(
            initialSystemPrompts = systemPrompts,
            tools = tools,
            getLLMConnectionConfig = { storage.llmConnectionConfig.value },
            llmNotConfiguredMessage = strings.llmNotConfigured,
        )
        dialogsState.update { dialogs -> dialogs + (description to dialog) }
    }
}
