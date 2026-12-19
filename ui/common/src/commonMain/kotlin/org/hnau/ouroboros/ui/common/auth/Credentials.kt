package org.hnau.ouroboros.ui.common.auth

import kotlinx.serialization.Serializable

@Serializable
data class Credentials(
    val login: Login,
    val password: Password,
)