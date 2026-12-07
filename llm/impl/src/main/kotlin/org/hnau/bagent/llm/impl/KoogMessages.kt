package org.hnau.bagent.llm.impl

import ai.koog.prompt.message.MessagePart
import ai.koog.prompt.message.RequestMetaInfo
import ai.koog.prompt.message.ResponseMetaInfo
import arrow.core.Either
import arrow.core.NonEmptyList
import arrow.core.left
import arrow.core.raise.either
import arrow.core.right
import arrow.core.toNonEmptyListOrNull
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.i18n.Strings
import org.hnau.bagent.llm.api.LLMAnswerPart
import org.hnau.bagent.llm.api.LLMMessage
import org.hnau.bagent.llm.api.fold
import org.hnau.bagent.llm.api.message.Message
import org.hnau.bagent.llm.api.message.ReasoningInfo
import org.hnau.bagent.llm.api.message.RequestMessage
import org.hnau.bagent.llm.api.message.fold
import org.hnau.bagent.llm.api.tool.ToolCallId
import org.hnau.bagent.llm.api.tool.ToolId
import org.hnau.commons.kotlin.foldNullable
import ai.koog.prompt.message.Message as KoogMessage

internal fun List<LLMMessage>.toKoogMessages(): List<KoogMessage> = fold(
    KoogMessagesAccumulator(
        messages = emptyList(),
        toolResults = emptyList(),
    ),
) { accumulator, message ->
    message.fold(
        ifRequest = { request -> accumulator.withMessage(request.toKoogMessage()) },
        ifAssistant = { parts -> accumulator.withMessage(parts.toKoogAssistant()) },
        ifToolResult = { callId, toolId, content, type ->
            accumulator.copy(
                toolResults = accumulator.toolResults + MessagePart.Tool.Result(
                    id = callId.id,
                    tool = toolId.id,
                    output = content,
                    isError = type.fold(
                        ifSuccess = { false },
                        ifError = { true },
                    ),
                ),
            )
        },
    )
}.flushedMessages()

private data class KoogMessagesAccumulator(
    val messages: List<KoogMessage>,
    val toolResults: List<MessagePart.Tool.Result>,
) {

    fun withMessage(
        message: KoogMessage,
    ): KoogMessagesAccumulator = KoogMessagesAccumulator(
        messages = flushedMessages() + message,
        toolResults = emptyList(),
    )

    fun flushedMessages(): List<KoogMessage> = toolResults
        .toNonEmptyListOrNull()
        .foldNullable(
            ifNull = { messages },
            ifNotNull = { results ->
                messages + KoogMessage.User(
                    parts = results,
                    metaInfo = RequestMetaInfo.Empty,
                )
            },
        )
}

private fun RequestMessage.toKoogMessage(): KoogMessage {
    val content = parts.joinToString(separator = "\n", transform = Message::text)
    return role.fold(
        ifSystem = { KoogMessage.System(content = content, metaInfo = RequestMetaInfo.Empty) },
        ifUser = { KoogMessage.User(content = content, metaInfo = RequestMetaInfo.Empty) },
    )
}

private fun NonEmptyList<LLMAnswerPart>.toKoogAssistant(): KoogMessage = KoogMessage.Assistant(
    parts = map { part ->
        part.fold(
            ifText = { message -> MessagePart.Text(text = message.text) },
            ifReasoning = { reasoning ->
                MessagePart.Reasoning(
                    content = reasoning.content,
                    summary = reasoning.summary,
                    encrypted = reasoning.encrypted,
                    id = reasoning.id,
                )
            },
            ifToolCall = { callId, toolId, arguments ->
                MessagePart.Tool.Call(
                    id = callId.id,
                    tool = toolId.id,
                    args = arguments,
                )
            },
        )
    },
    metaInfo = ResponseMetaInfo.Empty,
)

internal fun KoogMessage.Assistant.toLLMAnswerParts(
    strings: Strings,
): Either<MarkDown, NonEmptyList<LLMAnswerPart>> = either {
    parts
        .map { part -> part.toLLMAnswerPart().bind() }
        .toNonEmptyListOrNull()
        .foldNullable(
            ifNull = { raise(MarkDown(strings.llmEmptyAnswer)) },
            ifNotNull = { parts -> parts },
        )
}

private fun MessagePart.ResponsePart.toLLMAnswerPart(): Either<MarkDown, LLMAnswerPart> = when (this) {
    is MessagePart.Text -> LLMAnswerPart.Text(
        message = Message(text),
    ).right()

    is MessagePart.Reasoning -> LLMAnswerPart.Reasoning(
        reasoning = ReasoningInfo(
            content = content,
            summary = summary,
            encrypted = encrypted,
            id = id,
        ),
    ).right()

    is MessagePart.Tool.Call -> id.foldNullable(
        ifNull = { MarkDown("Tool call id is missing: $this").left() },
        ifNotNull = { id ->
            LLMAnswerPart.ToolCall(
                callId = ToolCallId(id),
                toolId = ToolId(tool),
                arguments = args,
            ).right()
        },
    )

    else -> MarkDown("Unsupported answer part: $this").left()
}
