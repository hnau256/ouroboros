package org.hnau.ouroboros.dto.memory

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

@JvmInline
@Serializable
value class MemoryRecord(
    val content: String,
)
