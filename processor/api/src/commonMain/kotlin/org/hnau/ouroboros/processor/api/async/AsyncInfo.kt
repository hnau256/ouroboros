package org.hnau.ouroboros.processor.api.async

import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.api.tool.ToolId

data class AsyncInfo(
    val toolId: ToolId,
    val description: MarkDown,
    val arguments: MarkDown,
    val cancel: suspend () -> Unit,
)