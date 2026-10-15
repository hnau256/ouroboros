package org.hnau.bagent.processor.plugin.tool

import kotlinx.serialization.Serializable
import org.hnau.bagent.processor.plugin.PluginId

@Serializable
data class ToolId<S : ToolSafeness>(
    val safeness: S,
    val pluginId: PluginId,
    val inPluginId: String,
)
