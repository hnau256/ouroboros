package org.hnau.bagent.db.settings

import kotlinx.serialization.json.Json
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.memory.MemoryState

private val llmConnectionConfigJson: Json = Json {
    classDiscriminator = "type"
    encodeDefaults = true
    ignoreUnknownKeys = true
}

private val memoryJson: Json = Json {
    encodeDefaults = true
    ignoreUnknownKeys = true
}

internal val llmConnectionConfigCodec: SettingCodec<LLMConnectionConfig?> =
    SettingCodec(
        decode = { raw ->
            raw?.let { nonNullRaw ->
                llmConnectionConfigJson.decodeFromString(
                    deserializer = LLMConnectionConfig.serializer(),
                    string = nonNullRaw,
                )
            }
        },
        encode = { config ->
            config?.let { nonNullConfig ->
                llmConnectionConfigJson.encodeToString(
                    serializer = LLMConnectionConfig.serializer(),
                    value = nonNullConfig,
                )
            }
        },
    )

internal val memoryStateCodec: SettingCodec<MemoryState> =
    SettingCodec(
        decode = { raw ->
            raw?.let { nonNullRaw ->
                memoryJson.decodeFromString(
                    deserializer = MemoryState.serializer(),
                    string = nonNullRaw,
                )
            } ?: MemoryState.Empty
        },
        encode = { state ->
            memoryJson.encodeToString(
                serializer = MemoryState.serializer(),
                value = state,
            )
        },
    )
