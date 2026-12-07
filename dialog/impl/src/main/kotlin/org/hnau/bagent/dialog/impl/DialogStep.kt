package org.hnau.bagent.dialog.impl

import kotlinx.serialization.json.JsonElement
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.bagent.dialog.api.tool.ToolCallId
import org.hnau.bagent.dialog.api.tool.ToolId
import org.hnau.bagent.dialog.impl.utils.DBMessage
import org.hnau.bagent.dialog.impl.utils.fold
import org.hnau.bagent.dialog.impl.utils.toolOrNull

@Fold
sealed interface DialogStep {

    val messageIndex: Int

    data class LLM(
        override val messageIndex: Int,
    ) : DialogStep

    data class Tools(
        override val messageIndex: Int,
        val calls: List<InProgressCall>,
    ) : DialogStep

    data class UserInput(
        override val messageIndex: Int,
    ) : DialogStep
}

data class InProgressCall(
    val callId: ToolCallId,
    val toolId: ToolId,
    val arguments: String,
    val state: JsonElement,
)

internal fun IndexedValue<DBMessage>.toDialogStep(): DialogStep = value.fold(
    ifRequest = { DialogStep.LLM(index) },
    ifAssistant = { parts -> parts.toDialogStep(index) },
)

private fun List<DBMessage.Assistant.Part>.toDialogStep(
    index: Int,
): DialogStep {
    val tools = mapNotNull(DBMessage.Assistant.Part::toolOrNull)
    val inProgress = tools.mapNotNull { part -> part.toInProgressCall() }
    return when {
        tools.isEmpty() -> DialogStep.UserInput(index)
        inProgress.isEmpty() -> DialogStep.LLM(index)
        else -> DialogStep.Tools(index, inProgress)
    }
}

private fun DBMessage.Assistant.Part.Tool.toInProgressCall(): InProgressCall? = state.fold(
    ifInProgress = { state ->
        InProgressCall(
            callId = callId,
            toolId = id,
            arguments = arguments,
            state = state,
        )
    },
    ifSuccess = { null },
    ifError = { null },
    ifSystemError = { null },
)

internal val DialogStep.toolCalls: List<InProgressCall>
    get() = fold(
        ifLLM = { emptyList() },
        ifTools = { _, calls -> calls },
        ifUserInput = { emptyList() },
    )
