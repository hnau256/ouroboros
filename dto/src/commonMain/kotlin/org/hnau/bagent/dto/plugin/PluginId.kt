package org.hnau.bagent.dto.plugin

import org.hnau.commons.kotlin.mapper.Mapper
import kotlin.jvm.JvmInline

@JvmInline
value class PluginId(
    val id: String,
) {

    companion object {

        val stringMapper: Mapper<String, PluginId> =
            Mapper(::PluginId, PluginId::id)
    }
}