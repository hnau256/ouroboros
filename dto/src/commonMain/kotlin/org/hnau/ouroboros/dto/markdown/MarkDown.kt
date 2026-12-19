package org.hnau.ouroboros.dto.markdown

import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.mapper.Mapper
import kotlin.jvm.JvmInline

@Serializable
@JvmInline
value class MarkDown(
    val text: String,
) {

    companion object {

        val stringMapper: Mapper<String, MarkDown> =
            Mapper(::MarkDown, MarkDown::text)
    }
}
