package org.hnau.bagent.ui.server

import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import org.hnau.bagent.ui.common.RootState
import org.hnau.bagent.ui.server.presenter.RootPresenter
import org.hnau.remotestate.server.remoteState

fun Application.bAgentModule(
    dependencies: RootPresenter.Dependencies,
    onError: (Throwable) -> Unit = {},
) {
    install(WebSockets)
    routing {
        remoteState(
            path = RootState.path,
            serializer = RootState.serializer(),
            onError = onError,
        ) { scope ->
            RootPresenter(
                scope = scope,
                dependencies = dependencies,
            ).state
        }
    }
}
