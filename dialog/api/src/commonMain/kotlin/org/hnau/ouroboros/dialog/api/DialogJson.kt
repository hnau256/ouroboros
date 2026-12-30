package org.hnau.ouroboros.dialog.api

import kotlinx.serialization.json.Json

val DialogJson: Json = Json {
    classDiscriminator = "type"
    encodeDefaults = true
    ignoreUnknownKeys = true
}
