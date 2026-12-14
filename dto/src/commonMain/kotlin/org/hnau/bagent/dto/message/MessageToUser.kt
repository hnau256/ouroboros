package org.hnau.bagent.dto.message

import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.markdown.MarkDown
import kotlin.jvm.JvmInline

@Serializable
@JvmInline
value class MessageToUser(
    val markDown: MarkDown,
)
