package org.hnau.ouroboros.processor.impl.async

import kotlinx.serialization.KSerializer
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.impl.circle.tool.ToolInfo

internal data class AsyncToolInfo<I, O>(
    val tool: ToolInfo<I, O>,
    val argumentSerializer: KSerializer<I>,
    val argumentDescriber: (I) -> MarkDown,
    val responseDescriber: (O) -> MarkDown,
)
