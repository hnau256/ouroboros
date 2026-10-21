package org.hnau.bagent.dto.message

import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.mapper.Mapper

@Serializable
@JvmInline
value class Message(
    val text: String,
) {

    companion object {

        val stringMapper: Mapper<String, Message> =
            Mapper(::Message, Message::text)
    }
}