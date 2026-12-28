package org.hnau.ouroboros.ui.common

import kotlinx.serialization.Serializable
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.api.tool.ToolId

@Serializable
data class AsyncState(
    val toolId: ToolId,
    val description: MarkDown,
    val arguments: MarkDown,
)
