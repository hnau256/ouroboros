package org.hnau.ouroboros.ui.client.model.server

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import kotlin.jvm.JvmInline
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold

@Serializable
@JvmInline
value class ServerHost private constructor(
    val value: String,
) {

    @Fold
    sealed interface Error {

        data object Empty : Error

        data object Invalid : Error
    }

    companion object {

        fun createOrError(
            raw: String,
        ): Either<Error, ServerHost> = either {
            val normalized = raw.trim()
            ensure(normalized.isNotEmpty()) { Error.Empty }
            ensure(
                normalized.none(Char::isWhitespace) &&
                    '/' !in normalized &&
                    ':' !in normalized
            ) { Error.Invalid }
            ServerHost(
                value = normalized,
            )
        }
    }
}
