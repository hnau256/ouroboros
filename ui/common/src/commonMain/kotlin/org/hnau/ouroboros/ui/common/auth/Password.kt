package org.hnau.ouroboros.ui.common.auth

import arrow.core.Either
import arrow.core.raise.either
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold
import kotlin.jvm.JvmInline

@Serializable
@JvmInline
value class Password private constructor(
    val login: String,
) {

    override fun toString(): String = "Password(***)"

    @Fold
    sealed interface ValidationError {

        data object Empty : ValidationError

    }

    companion object {

        fun createOrError(
            raw: String,
        ): Either<ValidationError, Password> = either {
            val nonEmpty = raw
                .takeIf(String::isNotEmpty)
                ?: raise(ValidationError.Empty)

            Password(
                login = nonEmpty
            )
        }
    }
}
