package org.hnau.ouroboros.processor.impl.memory.dto

import kotlinx.serialization.Serializable

@JvmInline
@Serializable
internal value class MemoryRecordId(
    val id: Int,
)