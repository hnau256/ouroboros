package org.hnau.bagent.processor.dto.plugin.tool

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import org.hnau.bagent.processor.dto.plugin.PluginId
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.plus
import org.hnau.commons.kotlin.mapper.stringSplit
import org.hnau.commons.kotlin.mapper.stringToStringsBySeparator
import org.hnau.commons.kotlin.serialization.MappingKSerializer

@Serializable(with = ToolId.Serializer::class)
data class ToolId(
    val safeness: ToolSafeness,
    val pluginId: PluginId,
    val inPluginId: String,
) {

    object Serializer : MappingKSerializer<String, ToolId>(
        base = String.serializer(),
        mapper = stringMapper,
    )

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
