package org.hnau.bagent.ui.server

import arrow.core.nonEmptyListOf
import io.ktor.server.application.Application
import org.hnau.bagent.db.UsersStorage
import org.hnau.bagent.ui.common.BAgentApiHandle
import org.hnau.bagent.ui.lib.server.ApiHandler
import org.hnau.bagent.ui.lib.server.apiModule

fun Application.bAgentApiModule(
    usersStorage: UsersStorage,
) {
    apiModule(
        nonEmptyListOf(
            ApiHandler.create { authByLoginAndPassword: BAgentApiHandle.AuthByLoginAndPassword ->
                BAgentApiHandle.AuthByLoginAndPassword.Response.UnknownCredentials as BAgentApiHandle.AuthByLoginAndPassword.Response
            },
            ApiHandler.create { getLastTaskMessage: BAgentApiHandle.GetLastTaskMessage ->
                getLastTaskMessage
                    .taskId
                    .handle(
                        usersStorage = usersStorage,
                    ) { userStorage, id -> 1 }
            }
        )
    )
}
