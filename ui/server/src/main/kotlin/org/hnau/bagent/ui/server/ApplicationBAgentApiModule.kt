package org.hnau.bagent.ui.server

import arrow.core.nonEmptyListOf
import io.ktor.server.application.Application
import org.hnau.bagent.ui.common.BAgentApiHandle
import org.hnau.bagent.ui.lib.server.ApiHandler
import org.hnau.bagent.ui.lib.server.apiModule
import org.hnau.bagent.ui.server.auth.Authenticator
import org.hnau.commons.kotlin.foldNullable

fun Application.bAgentApiModule(
    authenticator: Authenticator,
) {
    apiModule(
        nonEmptyListOf(
            ApiHandler.create { authByLoginAndPassword: BAgentApiHandle.AuthByLoginAndPassword ->
                authenticator
                    .authByLoginAndPassword(
                        login = authByLoginAndPassword.login,
                        password = authByLoginAndPassword.password,
                    )
                    .foldNullable(
                        ifNull = { BAgentApiHandle.AuthByLoginAndPassword.Response.UnknownCredentials },
                        ifNotNull = BAgentApiHandle.AuthByLoginAndPassword.Response::Success,
                    )
            },
            ApiHandler.create { getLastTaskMessage: BAgentApiHandle.GetLastTaskMessage ->
                getLastTaskMessage
                    .taskId
                    .handle(
                        authenticator = authenticator,
                    ) { userStorage, taskId -> 1 }
            },
        )
    )
}
