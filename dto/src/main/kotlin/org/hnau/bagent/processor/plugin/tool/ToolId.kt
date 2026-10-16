package org.hnau.bagent.processor.plugin.tool

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import org.hnau.bagent.processor.plugin.PluginId
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.plus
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
                    safeness = elements[0].let(ToolSafeness.stringMapper.direct),
                    pluginId = elements[1].let(PluginId.stringMapper.direct),
                    inPluginId = elements[2]
                )
            },
            reverse = { toolId ->
                listOf(
                    toolId.safeness.let(ToolSafeness.stringMapper.reverse),
                    toolId.pluginId.let(PluginId.stringMapper.reverse),
                    toolId.inPluginId
                )
            }
        )
    }
}
