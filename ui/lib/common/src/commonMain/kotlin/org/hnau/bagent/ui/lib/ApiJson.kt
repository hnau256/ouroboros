package org.hnau.bagent.ui.lib

import kotlinx.serialization.json.Json

val ApiJson: Json = Json {
    classDiscriminator = "type"
    encodeDefaults = true
    ignoreUnknownKeys = true
}
