package org.hnau.bagent.ui.server

import org.hnau.bagent.db.UserStorage
import org.hnau.bagent.db.UsersStorage
import org.hnau.bagent.ui.common.auth.Authorized
import org.hnau.bagent.ui.common.auth.AuthorizedResult

fun <I, O> Authorized<I>.handle(
    usersStorage: UsersStorage,
    block: (UserStorage, I) -> O,
): AuthorizedResult<O> {
    TODO()
}