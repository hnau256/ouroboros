package org.hnau.ouroboros.processor.api.user

import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.plus
import org.hnau.ouroboros.dto.markdown.MarkDown
import kotlin.jvm.JvmInline

@Serializable
@JvmInline
value class UserPrompt(
    val markDown: MarkDown,
) {

    companion object {

        val stringMapper: Mapper<String, UserPrompt> =
            MarkDown.stringMapper + Mapper(::UserPrompt, UserPrompt::markDown)
    }
}
