package org.hnau.bagent.processor

import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.json.Json
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.toMapper

internal const val LLMConnectionConfigKey = "llm_connection_config"

private val llmConnectionConfigJson: Json = Json {
    classDiscriminator = "type"
    encodeDefaults = true
    ignoreUnknownKeys = true
}

internal val llmConnectionConfigMapper: Mapper<String, LLMConnectionConfig?> =
    llmConnectionConfigJson.toMapper(LLMConnectionConfig.serializer().nullable)
