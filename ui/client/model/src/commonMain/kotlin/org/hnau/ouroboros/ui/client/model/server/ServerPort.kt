package org.hnau.ouroboros.ui.client.model.server

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import kotlin.jvm.JvmInline
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold

@Serializable
@JvmInline
value class ServerPort private constructor(
    val value: Int,
) {

    @Fold
    sealed interface Error {

        data object Empty : Error

        data object Invalid : Error
    }

    companion object {

        val default: ServerPort = ServerPort(42759)

        fun createOrError(
            raw: String,
        ): Either<Error, ServerPort> = either {
            val normalized = raw.trim()
            ensure(normalized.isNotEmpty()) { Error.Empty }
            val value = normalized.toIntOrNull()
            ensure(value != null && value in 1..65535) { Error.Invalid }
            ServerPort(
                value = value,
            )
        }
    }
}
