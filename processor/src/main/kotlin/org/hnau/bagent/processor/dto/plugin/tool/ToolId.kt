package org.hnau.bagent.processor.dto.plugin.tool

import org.hnau.bagent.processor.dto.plugin.PluginId
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.plus
import org.hnau.commons.kotlin.mapper.stringSplit
import org.hnau.commons.kotlin.mapper.stringToStringsBySeparator

data class ToolId(
    val safeness: ToolSafeness,
    val pluginId: PluginId,
    val inPluginId: String,
) {

    companion object {

        val stringMapper: Mapper<String, ToolId> = Mapper.stringToStringsBySeparator('_') + Mapper(
            direct = { elements ->
                ToolId(
                    safeness = ToolSafeness.stringMapper.direct(elements[0]),
                    pluginId = PluginId.stringMapper.direct(elements[1]),
                    inPluginId = elements[2]
                )
            },
            reverse = { toolId ->
                listOf(
                    ToolSafeness.stringMapper.reverse(toolId.safeness),
                    PluginId.stringMapper.reverse(toolId.pluginId),
                    toolId.inPluginId
                )
            }
        )
    }
}