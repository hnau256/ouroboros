package org.hnau.bagent.processor.message

import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrNull
import org.hnau.bagent.processor.message.TaskMessage.ResponsePart.ToolRequestRecord
import org.hnau.bagent.processor.plugin.tool.ToolCall
import org.hnau.bagent.processor.plugin.tool.ToolResponse
import org.hnau.commons.kotlin.KeyValue

fun ToolRequestRecord.toToolResponse(): KeyValue<ToolCall.Id, ToolResponse>? = state.foldRaw(
    ifAwaitingDecision = { null },
    ifAwaitingExecution = { null },
    ifCompleted = { KeyValue(request.id, it.result) },
)

fun TaskMessage.Kind.Assistant.toolResponses(): NonEmptyList<KeyValue<ToolCall.Id, ToolResponse>>? =
    parts
        .filterIsInstance<ToolRequestRecord>()
        .map { it.toToolResponse() ?: return null }
        .toNonEmptyListOrNull()
