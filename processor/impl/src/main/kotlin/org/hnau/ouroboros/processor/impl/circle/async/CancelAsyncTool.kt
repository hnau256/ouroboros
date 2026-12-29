package org.hnau.ouroboros.processor.impl.circle.async

import ai.koog.agents.core.tools.annotations.LLMDescription
import kotlinx.serialization.Serializable
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKey
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo

internal data object CancelAsyncTool {

    internal val id: ToolId = ToolId("async_cancel")

    @Serializable
    internal data class Argument(
        @LLMDescription("The 4-character key shown before the active async task description.")
        val id: AsciiKey,
    )

    internal fun create(
        cancel: (AsciiKey) -> Unit,
    ): ToolInfo<Argument, String> = ToolInfo.create(
        description = "Cancel an active async task by its 4-character key. " +
                "Cancellation will be applied after the circle finishes.",
    ) { argument ->
        cancel(argument.id)
        "Async task ${argument.id.code} will be canceled after the circle finishes."
    }
}