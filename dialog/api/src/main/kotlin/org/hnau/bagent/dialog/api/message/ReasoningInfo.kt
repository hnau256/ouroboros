package org.hnau.bagent.dialog.api.message

import kotlinx.serialization.Serializable

@Serializable
data class ReasoningInfo(
    val content: List<String>,
    val summary: List<String>? = null,
    val encrypted: String? = null,
    val id: String? = null,
)
