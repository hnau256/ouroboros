package org.hnau.bagent.dialog.impl.storage

import arrow.core.NonEmptyList
import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.dialog.impl.utils.DBToolState
import org.hnau.bagent.llm.api.tool.ToolCallId
import org.hnau.bagent.llm.api.tool.ToolId
import org.hnau.commons.gen.fold.annotations.Fold
import kotlin.time.Instant

data class LastMessage(
    val timestamp: Instant,
    val value: Value,
) {

    @Fold
    sealed interface Value {

        data object Request : Value

        data object Answer : Value

        data class ToolCalls(
            val calls: NonEmptyList<StoredToolCall>,
        ) : Value
    }
}

class StoredToolCall(
    val callId: ToolCallId,
    val toolId: ToolId,
    val arguments: String,
    val state: StateFlow<DBToolState>,
)
