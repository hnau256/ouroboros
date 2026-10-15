package org.hnau.bagent.processor.dto

import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrThrow
import org.hnau.bagent.processor.dto.TaskMessage.ResponsePart.ToolRequest
import org.hnau.bagent.processor.dto.plugin.tool.ToolCall
import org.hnau.bagent.processor.dto.plugin.tool.ToolResponse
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
            ifDenied = {
                KeyValue(
                    key = id,
                    value = ToolResponse(
                        output = it.reason,
                        isError = true,
                    ),
                )
            },
            ifExecuted = { KeyValue(id, it.result) },
        )
    },
)

fun TaskMessage.Kind.Assistant.toolResponses(): NonEmptyList<KeyValue<ToolCall.Id, ToolResponse>>? {
    val requests = parts.filterIsInstance<ToolRequest>()
    if (requests.isEmpty()) {
        return null
    }
    return requests
        .map { it.toToolResponse() ?: return null }
        .toNonEmptyListOrThrow()
}
