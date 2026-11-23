package org.hnau.bagent.ui.common.auth

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.foldNullable
import kotlin.jvm.JvmInline

@Serializable
@JvmInline
value class Login private constructor(
    val login: String,
) {

    sealed interface ValidationError {

        data object Empty : ValidationError
    }

    companion object {

        fun tryCreate(
            raw: String,
        ): Either<ValidationError, Login> = raw
            .takeIf(String::isNotEmpty)
            .foldNullable(
                ifNull = { ValidationError.Empty.left() },
                ifNotNull = { it.let(::Login).right() }
            )
    }
}
