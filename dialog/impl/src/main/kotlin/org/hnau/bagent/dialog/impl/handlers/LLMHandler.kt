package org.hnau.bagent.dialog.impl.handlers

import arrow.core.Either
import arrow.core.NonEmptyList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import org.hnau.bagent.dialog.api.tool.ToolDefinition
import org.hnau.bagent.dialog.impl.utils.DBMessage
import org.hnau.bagent.dialog.impl.utils.toDBPart
import org.hnau.bagent.dialog.impl.utils.toDescriptor
import org.hnau.bagent.dialog.impl.utils.toLLMMessages
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.llm.api.LLMAnswerPart
import org.hnau.bagent.llm.api.LLMMessage
import org.hnau.bagent.llm.api.ToolDescriptor
import org.hnau.bagent.llm.api.tool.ToolId
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope

internal class LLMFailure(
    val error: MarkDown,
    val retry: suspend () -> Unit,
)

internal fun CoroutineScope.handleLLM(
    addAnswer: suspend (NonEmptyList<DBMessage.Assistant.Part>) -> Unit,
    messages: Flow<NonEmptyList<DBMessage>>,
    getTools: suspend () -> Map<ToolId, ToolDefinition<*, *, *, *, *>>,
    llm: suspend (messages: NonEmptyList<LLMMessage>, tools: List<ToolDescriptor>) -> Either<MarkDown, NonEmptyList<LLMAnswerPart>>,
): StateFlow<LLMFailure?> {
    val attempt = MutableStateFlow(0)
    return attempt
        .mapWithScope(this) { attemptScope, _ ->
            attemptScope.requestLLM(
                addAnswer = addAnswer,
                messages = messages,
                getTools = getTools,
                llm = llm,
                retry = { attempt.update(Int::inc) },
            )
        }
        .flatMapState(this) { failure -> failure }
}

private fun CoroutineScope.requestLLM(
    addAnswer: suspend (NonEmptyList<DBMessage.Assistant.Part>) -> Unit,
    messages: Flow<NonEmptyList<DBMessage>>,
    getTools: suspend () -> Map<ToolId, ToolDefinition<*, *, *, *, *>>,
    llm: suspend (messages: NonEmptyList<LLMMessage>, tools: List<ToolDescriptor>) -> Either<MarkDown, NonEmptyList<LLMAnswerPart>>,
    retry: suspend () -> Unit,
): StateFlow<LLMFailure?> = flow {
    val tools = getTools()
    llm(
        messages.first().flatMap { message -> message.toLLMMessages(tools) },
        tools.map { (toolId, tool) -> tool.toDescriptor(toolId) },
    ).fold(
        ifLeft = { error -> emit(LLMFailure(error, retry)) },
        ifRight = { answer -> addAnswer(answer.map { part -> part.toDBPart(tools) }) },
    )
}.stateIn(this, SharingStarted.Eagerly, null)
