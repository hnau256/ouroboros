package org.hnau.bagent.ui.server

import io.ktor.server.application.Application
import org.hnau.bagent.ui.common.RootState
import org.hnau.bagent.ui.server.model.RootModel
import org.hnau.remotestate.server.remoteStateModule

fun Application.bAgentModule(
    dependencies: RootModel.Dependencies,
    onError: (Throwable) -> Unit = {},
) {
    remoteStateModule(
        serializer = RootState.serializer(),
        onError = onError,
    ) { scope, sessionId ->
        RootModel(
            scope = scope,
            dependencies = dependencies,
            sessionId = sessionId,
        ).state
    }
}
