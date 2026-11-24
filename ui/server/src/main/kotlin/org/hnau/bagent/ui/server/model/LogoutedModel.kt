package org.hnau.bagent.ui.server.model

import org.hnau.bagent.ui.common.LogoutedState
import org.hnau.bagent.ui.common.auth.Credentials

class LogoutedModel(
    login: suspend (Credentials) -> Boolean,
) {

    val state: LogoutedState = LogoutedState(
        login = { credentials -> login(credentials) },
    )
}
