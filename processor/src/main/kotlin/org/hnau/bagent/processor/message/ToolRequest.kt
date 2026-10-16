package org.hnau.bagent.processor.message

import kotlinx.serialization.Serializable
import org.hnau.bagent.processor.plugin.tool.ToolCall

@Serializable
data class ToolRequest(
    val id: ToolCall.Id,
    val call: ToolCall,
)
