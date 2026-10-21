package org.hnau.bagent.dto.message

import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.plugin.tool.ToolCall

@Serializable
data class ToolRequest(
    val id: ToolCall.Id,
    val call: ToolCall,
)
