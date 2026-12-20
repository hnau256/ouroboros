package org.hnau.ouroboros.dto.llm

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

@JvmInline
@Serializable
value class ModelId(
    val id: String,
)