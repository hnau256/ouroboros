package org.hnau.bagent.dto.plugin.tool

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import org.hnau.commons.kotlin.mapper.Mapper

@Serializable
@JvmInline
value class JsonContent(
    val json: String,
) {

    companion object {

        val stringMapper: Mapper<String, JsonContent> =
            Mapper(::JsonContent, JsonContent::json)
    }
}