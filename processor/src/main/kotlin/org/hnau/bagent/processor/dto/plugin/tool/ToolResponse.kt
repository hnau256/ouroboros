package org.hnau.bagent.processor.dto.plugin.tool

import org.hnau.commons.kotlin.mapper.Mapper

@JvmInline
value class ToolResponse(
    val content: String,
) {

    companion object {

        val stringMapper: Mapper<String, ToolResponse> =
            Mapper(::ToolResponse, ToolResponse::content)
    }
}