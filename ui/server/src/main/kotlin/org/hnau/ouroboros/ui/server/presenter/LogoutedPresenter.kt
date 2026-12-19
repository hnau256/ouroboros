package org.hnau.ouroboros.ui.server.presenter

import arrow.core.Either
import org.hnau.ouroboros.ui.common.LogoutedState
import org.hnau.ouroboros.ui.common.auth.Credentials

class LogoutedPresenter(
    login: suspend (Credentials) -> Either<LogoutedState.LoginError, Unit>,
) {

    val state: LogoutedState = LogoutedState(
        login = { credentials -> login(credentials) },
    )
}
