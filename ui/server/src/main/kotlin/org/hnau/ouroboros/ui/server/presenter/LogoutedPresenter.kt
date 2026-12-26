package org.hnau.ouroboros.ui.server.presenter

import arrow.core.Either
import org.hnau.ouroboros.ui.common.LogoutedState
import org.hnau.ouroboros.ui.common.auth.Credentials

internal class LogoutedPresenter(
    login: suspend (Credentials) -> Either<LogoutedState.LoginError, Unit>,
) {

    internal val state: LogoutedState = LogoutedState(
        login = { credentials -> login(credentials) },
    )
}
