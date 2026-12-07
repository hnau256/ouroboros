package org.hnau.bagent.llm.api

import org.hnau.bagent.llm.api.tool.ToolId

data class ToolDescriptor(
    val id: ToolId,
    val description: String,
    val requiredParameters: List<ToolParameter>,
    val optionalParameters: List<ToolParameter>,
)
