package org.hnau.ouroboros.ui.common.auth

import arrow.core.Either
import arrow.core.raise.either
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold
import kotlin.jvm.JvmInline

@Serializable
@JvmInline
value class Login private constructor(
    val login: String,
) {

    @Fold
    sealed interface ValidationError {

        data object Empty : ValidationError

    }

    companion object {

        fun createOrError(
            raw: String,
        ): Either<ValidationError, Login> = either {
            val nonEmpty = raw
                .takeIf(String::isNotEmpty)
                ?: raise(ValidationError.Empty)

            Login(
                login = nonEmpty
            )
        }
    }
}
