package org.hnau.bagent.db

import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.markdown.MarkDown

@Serializable
@JvmInline
value class Description(
    val markDown: MarkDown,
)