package org.hnau.ouroboros.db

import kotlinx.serialization.Serializable
import org.hnau.ouroboros.dto.markdown.MarkDown

@Serializable
@JvmInline
value class Description(
    val markDown: MarkDown,
)