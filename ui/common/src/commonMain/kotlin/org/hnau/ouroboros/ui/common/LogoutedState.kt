@file:UseSerializers(
    EitherSerializer::class,
)

package org.hnau.ouroboros.ui.common

import arrow.core.Either
import arrow.core.serialization.EitherSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.ouroboros.ui.common.auth.Credentials
import org.hnau.remotestate.common.RemoteFunction


@Serializable
data class LogoutedState(
    val login: RemoteFunction<Credentials, Either<LoginError, Unit>>,
) {

    @Fold
    @Serializable
    sealed interface LoginError {

        @Serializable
        @SerialName("unknown_credentials")
        data object UnknownCredentials: LoginError
    }
}