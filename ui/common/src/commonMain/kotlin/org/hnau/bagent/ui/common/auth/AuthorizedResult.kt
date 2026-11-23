package org.hnau.bagent.ui.common.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold


@Serializable
@Fold
sealed interface AuthorizedResult<out T> {

    @Serializable
    @SerialName("success")
    data class Success<out T>(
        val value: T,
    ) : AuthorizedResult<T>

    @Serializable
    @SerialName("error")
    data object Error: AuthorizedResult<Nothing>
}