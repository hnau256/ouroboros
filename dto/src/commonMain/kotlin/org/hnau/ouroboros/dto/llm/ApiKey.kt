package org.hnau.ouroboros.dto.llm

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

@Serializable
@JvmInline
value class ApiKey private constructor(
    val value: String,
) {

    override fun toString(): String = "ApiKey(***)"

    companion object {

        fun tryCreate(
            raw: String,
        ): ApiKey? = raw
            .takeIf(String::isNotEmpty)
            ?.let(::ApiKey)

        fun create(
            raw: String,
        ): ApiKey = tryCreate(raw)
            ?: error("Api key must not be empty")
    }
}
