package org.hnau.bagent.processor.dto.plugin.tool

import org.hnau.bagent.processor.dto.JsonContent
import org.hnau.commons.kotlin.mapper.Mapper

data class ToolCall(
    val tool: ToolId,
    val arguments: Map<String, JsonContent>,
) {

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