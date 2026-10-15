package org.hnau.bagent.processor.plugin.tool

import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.mapper.Mapper

@Serializable
data class ToolCall<S : ToolSafeness>(
    val tool: ToolId<S>,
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
