package org.hnau.ouroboros.ui.server

import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import org.hnau.ouroboros.ui.common.RootState
import org.hnau.ouroboros.ui.server.presenter.RootPresenter
import org.hnau.remotestate.server.remoteState

fun Application.ouroborosModule(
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
