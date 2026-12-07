package org.hnau.bagent.llm.api.tool

import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.mapper.Mapper

@Serializable
@JvmInline
value class ToolId(
    val id: String,
) {

    companion object {

        val stringMapper: Mapper<String, ToolId> =
            Mapper(::ToolId, ToolId::id)
    }
}
