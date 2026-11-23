package org.hnau.bagent.ui.common.auth

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import kotlinx.serialization.Serializable
import org.hnau.commons.kotlin.foldNullable
import kotlin.jvm.JvmInline

@Serializable
@JvmInline
value class Password private constructor(
    val password: String,
) {

    override fun toString(): String = "Password(***)"

    sealed interface ValidationError {

        data object Empty : ValidationError
    }

    companion object {

        fun tryCreate(
            raw: String,
        ): Either<ValidationError, Password> = raw
            .takeIf(String::isNotEmpty)
            .foldNullable(
                ifNull = { ValidationError.Empty.left() },
                ifNotNull = { it.let(::Password).right() }
            )
    }
}
