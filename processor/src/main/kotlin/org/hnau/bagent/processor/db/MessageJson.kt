package org.hnau.bagent.processor.db

import kotlinx.serialization.json.Json

internal val messageJson: Json = Json {
    classDiscriminator = "type"
    encodeDefaults = true
    ignoreUnknownKeys = true
}
