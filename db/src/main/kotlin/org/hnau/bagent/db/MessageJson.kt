package org.hnau.bagent.db

import kotlinx.serialization.json.Json

internal val JsonDB: Json = Json {
    classDiscriminator = "type"
    encodeDefaults = true
    ignoreUnknownKeys = true
}
