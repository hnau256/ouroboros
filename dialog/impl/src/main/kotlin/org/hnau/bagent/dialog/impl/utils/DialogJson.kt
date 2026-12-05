package org.hnau.bagent.dialog.impl.utils

import kotlinx.serialization.json.Json

internal val DialogJson: Json = Json {
    classDiscriminator = "type"
    encodeDefaults = true
    ignoreUnknownKeys = true
}
