package org.hnau.ouroboros.processor.async

import kotlinx.serialization.KSerializer
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.circle.tool.ToolInfo

data class AsyncToolInfo<I, O>(
    val tool: ToolInfo<I, O>,
    val argumentSerializer: KSerializer<I>,
    val argumentDescriber: (I) -> MarkDown,
    val responseDescriber: (O) -> MarkDown,
)
