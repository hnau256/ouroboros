package org.hnau.ouroboros.processor.impl.circle.async

import ai.koog.agents.core.tools.annotations.LLMDescription
import kotlinx.serialization.Serializable
import org.hnau.ouroboros.dto.asciikey.AsciiKey
import org.hnau.ouroboros.processor.api.async.AsyncLaunchId
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo
import org.hnau.ouroboros.processor.impl.tool.AsciiKeyLLMDescription

internal data object CancelAsyncTool {

    internal val id: ToolId = ToolId("async_cancel")

    @Serializable
    internal data class Argument(
        @LLMDescription(AsciiKeyLLMDescription)
        val id: AsyncLaunchId,
    )

    internal fun create(
        cancel: (AsyncLaunchId) -> Unit,
    ): ToolInfo<Argument, String> = ToolInfo.create(
        description = "Cancel an active async task by its ${AsciiKey.KEY_LENGTH}-character key. " +
                "Cancellation will be applied after the circle finishes.",
    ) { argument ->
        cancel(argument.id)
        "Async task ${argument.id.key.code} will be canceled after the circle finishes."
    }
}
