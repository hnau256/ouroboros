package org.hnau.bagent.processor.message

import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrNull
import org.hnau.bagent.processor.message.TaskMessage.ResponsePart.ToolRequest
import org.hnau.bagent.processor.plugin.tool.ToolCall
import org.hnau.bagent.processor.plugin.tool.ToolResponse
import org.hnau.commons.kotlin.KeyValue

fun ToolRequest.toToolResponse(): KeyValue<ToolCall.Id, ToolResponse>? = kind.foldRaw(
    ifSafe = { kind ->
        kind.state.foldRaw(
            ifAwaitingExecution = { null },
            ifExecuted = { KeyValue(id, it.result) },
        )
    },
    ifUnsafe = { kind ->
        kind.state.foldRaw(
            ifAwaitingDecision = { null },
            ifAwaitingExecution = { null },
            ifCompleted = { KeyValue(id, it.result) },
        )
    },
)

fun TaskMessage.Kind.Assistant.toolResponses(): NonEmptyList<KeyValue<ToolCall.Id, ToolResponse>>? =
    parts
        .filterIsInstance<ToolRequest>()
        .map { it.toToolResponse() ?: return null }
        .toNonEmptyListOrNull()
