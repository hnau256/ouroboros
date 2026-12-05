package org.hnau.bagent.dialog.api.tool

import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.mapper.Mapper
import kotlin.jvm.JvmInline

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
