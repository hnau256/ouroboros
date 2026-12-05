package org.hnau.bagent.dialog.api.tool

import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.mapper.Mapper
import kotlin.jvm.JvmInline

@Serializable
@JvmInline
value class ToolCallId(
    val id: String,
) {

    companion object {

        val stringMapper: Mapper<String, ToolCallId> =
            Mapper(::ToolCallId, ToolCallId::id)
    }
}
