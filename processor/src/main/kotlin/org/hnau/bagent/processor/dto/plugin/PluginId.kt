package org.hnau.bagent.processor.dto.plugin

import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.mapper.Mapper

@Serializable
@JvmInline
value class PluginId(
    val id: String,
) {

    companion object {

        val stringMapper: Mapper<String, PluginId> =
            Mapper(::PluginId, PluginId::id)
    }
}