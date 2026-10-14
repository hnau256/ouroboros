package org.hnau.bagent.processor.dto.plugin

import org.hnau.commons.kotlin.mapper.Mapper

@JvmInline
value class PluginId(
    val id: String,
) {

    companion object {

        val stringMapper: Mapper<String, PluginId> =
            Mapper(::PluginId, PluginId::id)
    }
}