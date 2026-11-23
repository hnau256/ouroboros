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
            ApiHandler.create { handle: BAgentApiHandle.GetLastTaskMessage ->
                1
            }
        )
    )
}
