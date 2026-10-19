package org.hnau.bagent.dto.message

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("text")
data class TextPart(
    val message: Message,
)
