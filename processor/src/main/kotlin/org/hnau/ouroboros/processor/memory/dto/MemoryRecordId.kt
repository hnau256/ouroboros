package org.hnau.ouroboros.processor.memory.dto

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

@JvmInline
@Serializable
value class MemoryRecordId(
    val id: Int,
)