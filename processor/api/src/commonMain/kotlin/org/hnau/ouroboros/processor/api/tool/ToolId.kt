package org.hnau.ouroboros.processor.api.tool

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

@Serializable
@JvmInline
value class ToolId(
    val id: String,
)
