package org.hnau.ouroboros.processor.api.message

import kotlinx.serialization.Serializable
import org.hnau.ouroboros.dto.markdown.MarkDown
import kotlin.jvm.JvmInline

@Serializable
@JvmInline
value class MessageToUser(
    val markDown: MarkDown,
)
