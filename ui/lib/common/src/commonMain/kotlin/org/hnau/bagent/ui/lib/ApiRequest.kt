package org.hnau.bagent.ui.lib

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
class ApiRequest(
    val type: String,
    val value: JsonElement,
)
