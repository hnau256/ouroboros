package org.hnau.bagent.dialog.impl.handlers

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import org.hnau.bagent.dialog.impl.DialogDependencies
import org.hnau.bagent.dialog.impl.storage.DialogStorage
import org.hnau.bagent.dialog.impl.utils.toDBPart
import org.hnau.bagent.dialog.impl.utils.toDescriptor
import org.hnau.bagent.dialog.impl.utils.toLLMMessages
import org.hnau.bagent.dialog.impl.utils.toTools
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope

internal class LLMFailure(
    val error: MarkDown,
    val retry: suspend () -> Unit,
)

internal fun <S> CoroutineScope.handleLLM(
    storage: DialogStorage<S>,
    dependencies: DialogDependencies<S>,
): StateFlow<LLMFailure?> {
    val attempt = MutableStateFlow(0)
    return attempt
        .mapWithScope(this) { attemptScope, _ ->
            attemptScope.requestLLM(
                storage = storage,
                dependencies = dependencies,
                retry = { attempt.update(Int::inc) },
            )
        }
        .flatMapState(this) { failure -> failure }
}

private fun <S> CoroutineScope.requestLLM(
    storage: DialogStorage<S>,
    dependencies: DialogDependencies<S>,
    retry: suspend () -> Unit,
): StateFlow<LLMFailure?> = flow {
    val tools = dependencies.getTools(storage.record.value.state)
    val messages = storage.messages.first()
    dependencies
        .llm(
            messages.flatMap { message -> message.toLLMMessages(tools.toTools()) },
            tools.map { (toolId, dialogTool) -> dialogTool.tool.toDescriptor(toolId) },
        )
        .fold(
            ifLeft = { error -> emit(LLMFailure(error, retry)) },
            ifRight = { answer -> storage.addAssistantMessage(answer.map { part -> part.toDBPart(tools) }) },
        )
}.stateIn(this, SharingStarted.Eagerly, null)
