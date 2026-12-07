package org.hnau.bagent.dialog.impl

import kotlinx.serialization.json.JsonElement
import org.hnau.bagent.dialog.api.tool.ToolCallId
import org.hnau.bagent.dialog.api.tool.ToolId
import org.hnau.bagent.dialog.impl.utils.DBMessage
import org.hnau.bagent.dialog.impl.utils.DBToolState

internal sealed interface DialogStep {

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

internal data class InProgressCall(
    val callId: ToolCallId,
    val toolId: ToolId,
    val arguments: String,
    val state: JsonElement,
)

internal fun IndexedValue<DBMessage>.toDialogStep(): DialogStep = when (val message = value) {
    is DBMessage.Request -> DialogStep.LLM(index)
    is DBMessage.Assistant -> message.toDialogStep(index)
}

private fun DBMessage.Assistant.toDialogStep(
    index: Int,
): DialogStep {
    val tools = parts.filterIsInstance<DBMessage.Assistant.Part.Tool>()
    val inProgress = tools.mapNotNull { part ->
        (part.state as? DBToolState.InProgress)?.let { state ->
            InProgressCall(
                callId = part.callId,
                toolId = part.id,
                arguments = part.arguments,
                state = state.state,
            )
        }
    }
    return when {
        tools.isEmpty() -> DialogStep.UserInput(index)
        inProgress.isEmpty() -> DialogStep.LLM(index)
        else -> DialogStep.Tools(index, inProgress)
    }
}
