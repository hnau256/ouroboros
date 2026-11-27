package org.hnau.bagent.ui.common

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hnau.bagent.ui.common.auth.Credentials
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.remotestate.common.RemoteFunction


@Serializable
data class LogoutedState(
    val login: RemoteFunction<Credentials, Boolean>,
) {

    @Fold
    @Serializable
    sealed interface LoginError {

        @Serializable
        @SerialName("unknown_credentials")
        data object UnknownCredentials: LoginError
    }
}