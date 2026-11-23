package org.hnau.bagent.ui.common.auth

import kotlinx.serialization.Serializable

@Serializable
data class Authorized<out T>(
    val sessionToken: SessionToken,
    val value: T,
)