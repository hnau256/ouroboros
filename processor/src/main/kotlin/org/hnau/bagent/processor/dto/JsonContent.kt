package org.hnau.bagent.processor.dto

import org.hnau.commons.kotlin.mapper.Mapper

@JvmInline
value class JsonContent(
    val json: String,
) {

    companion object {

        val stringMapper: Mapper<String, JsonContent> =
            Mapper(::JsonContent, JsonContent::json)
    }
}