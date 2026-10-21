package org.hnau.bagent.dto.plugin.tool

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import org.hnau.commons.kotlin.mapper.Mapper

@Serializable
data class ToolCall(
    val tool: ToolId,
    val arguments: Map<String, JsonContent>,
) {

    @Serializable
    @JvmInline
    value class Id(
        val id: String,
    ) {

        companion object {

            val stringMapper: Mapper<String, Id> =
                Mapper(::Id, Id::id)
        }
    }
}
