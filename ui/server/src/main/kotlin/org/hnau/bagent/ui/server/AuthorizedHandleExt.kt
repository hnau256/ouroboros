package org.hnau.bagent.ui.server

import org.hnau.bagent.db.UserStorage
import org.hnau.bagent.ui.common.auth.Authorized
import org.hnau.bagent.ui.common.auth.AuthorizedResult
import org.hnau.bagent.ui.server.auth.Authenticator
import org.hnau.commons.kotlin.foldNullable

suspend fun <I, O> Authorized<I>.handle(
    authenticator: Authenticator,
    block: suspend (UserStorage, I) -> O,
): AuthorizedResult<O> = authenticator
    .resolve(sessionToken)
    .foldNullable(
        ifNull = { AuthorizedResult.Error },
        ifNotNull = { userStorage ->
            AuthorizedResult.Success(block(userStorage, value))
        }
    )
