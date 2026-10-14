package org.hnau.bagent.processor.dto

import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.nameToEnum

@Fold
@Serializable
enum class MessageRole {
    System,
    User,
    Assistant;

    companion object {

        val stringMapper: Mapper<String, MessageRole> =
            Mapper.nameToEnum<MessageRole>()
    }
}
