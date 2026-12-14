package org.hnau.bagent.processor.async

import kotlinx.serialization.KSerializer
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.processor.circle.tool.ToolInfo

data class AsyncToolInfo<I, O>(
    val tool: ToolInfo<I, O>,
    val argumentSerializer: KSerializer<I>,
    val responseDescriber: (O) -> MarkDown,
)
