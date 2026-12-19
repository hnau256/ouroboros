package org.hnau.ouroboros.db

import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class ToolId(
    val id: String,
)