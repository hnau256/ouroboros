package org.hnau.bagent.processor.plugin.tool

import kotlinx.serialization.Serializable

@Serializable
data class ToolResponse(
    val output: String,
    val isError: Boolean = false,
)
