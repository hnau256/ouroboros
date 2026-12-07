package org.hnau.bagent.dialog.impl.storage

import kotlinx.coroutines.flow.StateFlow
import org.hnau.bagent.dialog.api.tool.ToolCallId
import org.hnau.bagent.dialog.api.tool.ToolId
import org.hnau.bagent.dialog.impl.utils.DBToolState
import org.hnau.commons.gen.fold.annotations.Fold
import kotlin.time.Instant

data class LastMessage(
    val timestamp: Instant,
    val value: Value,
) {

    @Fold
    sealed interface Value {

        data object Request : Value

        data class Assistant(
            val toolCalls: List<StoredToolCall>,
        ) : Value
    }
}

class StoredToolCall(
    val callId: ToolCallId,
    val toolId: ToolId,
    val arguments: String,
    val state: StateFlow<DBToolState>,
)
