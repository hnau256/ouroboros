package org.hnau.bagent.ui.server.model

import arrow.core.Either
import org.hnau.bagent.ui.common.LogoutedState
import org.hnau.bagent.ui.common.auth.Credentials

class LogoutedModel(
    login: suspend (Credentials) -> Either<LogoutedState.LoginError, Unit>,
) {

    val state: LogoutedState = LogoutedState(
        login = { credentials -> login(credentials) },
    )
}
