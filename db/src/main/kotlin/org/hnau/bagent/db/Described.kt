package org.hnau.bagent.db

import kotlinx.serialization.Serializable

@Serializable
data class Described<out T>(
    val description: Description,
    val value: T,
)