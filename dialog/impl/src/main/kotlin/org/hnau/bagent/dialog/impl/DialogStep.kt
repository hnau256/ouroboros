package org.hnau.bagent.dialog.impl

import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrNull
import org.hnau.bagent.dialog.api.tool.ToolCallId
import org.hnau.bagent.dialog.api.tool.ToolId
import org.hnau.bagent.dialog.impl.utils.DBMessage
import org.hnau.bagent.dialog.impl.utils.DBToolState
import org.hnau.bagent.dialog.impl.utils.fold
import org.hnau.bagent.dialog.impl.utils.toolOrNull
import org.hnau.commons.gen.fold.annotations.Fold

@Fold
sealed interface DialogStep {

    val messageIndex: Int

    data class LLM(
        override val messageIndex: Int,
    ) : DialogStep

    data class Tools(
        override val messageIndex: Int,
        val calls: NonEmptyList<ToolCallInfo>,
    ) : DialogStep

    data class UserInput(
        override val messageIndex: Int,
    ) : DialogStep
}

data class ToolCallInfo(
    val callId: ToolCallId,
    val toolId: ToolId,
    val arguments: String,
)

internal fun IndexedValue<DBMessage>.toDialogStep(): DialogStep = value.fold(
    ifRequest = { DialogStep.LLM(index) },
    ifAssistant = { parts -> parts.toDialogStep(index) },
)

private fun List<DBMessage.Assistant.Part>.toDialogStep(
    index: Int,
): DialogStep = this
    .mapNotNull(DBMessage.Assistant.Part::toolOrNull)
    .toNonEmptyListOrNull()
    ?.toDialogStep(index)
    ?: DialogStep.UserInput(index)

private fun NonEmptyList<DBMessage.Assistant.Part.Tool>.toDialogStep(
    index: Int,
): DialogStep = when (any { tool -> tool.state.isInProgress }) {
    true -> DialogStep.Tools(
        messageIndex = index,
        calls = map { tool ->
            ToolCallInfo(
                callId = tool.callId,
                toolId = tool.id,
                arguments = tool.arguments,
            )
        },
    )

    false -> DialogStep.LLM(index)
}

private val DBToolState.isInProgress: Boolean
    get() = fold(
        ifInProgress = { true },
        ifSuccess = { false },
        ifError = { false },
        ifSystemError = { false },
    )
