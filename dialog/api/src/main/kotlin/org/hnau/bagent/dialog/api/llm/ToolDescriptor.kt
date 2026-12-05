package org.hnau.bagent.dialog.api.llm

import kotlinx.serialization.json.JsonObject
import org.hnau.bagent.dialog.api.tool.ToolId

data class ToolDescriptor(
    val id: ToolId,
    val description: String,
    val parameters: JsonObject,
)
