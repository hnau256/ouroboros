package org.hnau.bagent.ui.lib

import kotlinx.serialization.json.Json

val ApiJson: Json = Json {
    classDiscriminator = ApiTypeField

    // Must stay false: the client assembles the polymorphic object manually
    // (type field + payload fields), while array polymorphism would produce
    // ["type", payload] and break the wire protocol.
    useArrayPolymorphism = false

    encodeDefaults = true
    ignoreUnknownKeys = true
}
