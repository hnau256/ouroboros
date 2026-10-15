package org.hnau.bagent.processor.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("text")
data class TextPart(
    val message: Message,
)
