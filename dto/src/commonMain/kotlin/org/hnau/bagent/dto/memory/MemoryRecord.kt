package org.hnau.bagent.dto.memory

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

@JvmInline
@Serializable
value class MemoryRecord(
    val content: String,
)
