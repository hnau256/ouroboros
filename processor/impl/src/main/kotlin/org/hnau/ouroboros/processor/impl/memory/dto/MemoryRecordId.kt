package org.hnau.ouroboros.processor.impl.memory.dto

import kotlinx.serialization.Serializable

@JvmInline
@Serializable
value class MemoryRecordId(
    val id: Int,
)