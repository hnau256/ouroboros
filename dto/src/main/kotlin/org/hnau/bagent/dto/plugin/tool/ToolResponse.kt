package org.hnau.bagent.dto.plugin.tool

import kotlinx.serialization.Serializable

@Serializable
data class ToolResponse(
    val output: String,
    val isError: Boolean = false,
)
