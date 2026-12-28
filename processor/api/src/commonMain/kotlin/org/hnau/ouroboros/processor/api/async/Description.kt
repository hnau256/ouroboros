package org.hnau.ouroboros.processor.api.async

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import org.hnau.ouroboros.dto.markdown.MarkDown

@Serializable
@JvmInline
value class Description(
    val markDown: MarkDown,
)
