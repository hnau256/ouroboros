package org.hnau.ouroboros.dto.llm

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

@JvmInline
@Serializable
value class ModelId private constructor(
    val id: String,
) {

    companion object {

        fun tryCreate(
            raw: String,
        ): ModelId? = raw
            .takeIf(String::isNotEmpty)
            ?.let(::ModelId)

        fun create(
            raw: String,
        ): ModelId = tryCreate(raw)
            ?: error("Model id must not be empty")
    }
}