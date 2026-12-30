package org.hnau.ouroboros.dialog.impl

import arrow.core.toNonEmptyListOrNull
import org.hnau.ouroboros.dialog.api.message.AssistantPart
import org.hnau.ouroboros.dialog.api.message.DialogMessage
import org.hnau.ouroboros.dialog.api.message.fold
import org.hnau.ouroboros.dialog.api.message.foldRaw

internal fun DialogMessage.isActive(): Boolean = fold(
    ifRequest = { _, _ -> true },
    ifAssistant = { parts ->
        parts
            .mapNotNull(AssistantPart::toolCallOrNull)
            .toNonEmptyListOrNull() != null
    },
)

internal fun AssistantPart.toolCallOrNull(): AssistantPart.ToolCall? = foldRaw(
    ifText = { null },
    ifReasoning = { null },
    ifToolCall = { it },
)
