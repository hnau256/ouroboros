package org.hnau.bagent.app.utils.server

import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import org.hnau.bagent.db.PasswordCredentialsStorage
import org.hnau.bagent.db.SessionsStorage
import org.hnau.bagent.ui.server.auth.Authenticator
import org.hnau.bagent.ui.server.bAgentModule
import org.hnau.bagent.ui.server.presenter.RootPresenter
import org.hnau.commons.gen.pipe.annotations.Pipe

@Pipe
interface HandleUIServerDependencies {

    val uiServerPort: Int

    fun sessionsStorage(): SessionsStorage.Dependencies

    fun passwordCredentialsStorage(): PasswordCredentialsStorage.Dependencies

    fun authenticator(
        passwordCredentialsStorage: PasswordCredentialsStorage,
    ): Authenticator.Dependencies

    fun root(
        sessionsStorage: SessionsStorage,
        authenticator: Authenticator,
    ): RootPresenter.Dependencies
}

suspend fun handleUIServer(
    scope: CoroutineScope,
    dependencies: HandleUIServerDependencies,
) {

    val rootDependencies = dependencies.root(
        sessionsStorage = SessionsStorage.create(
            dependencies = dependencies.sessionsStorage(),
        ),
        authenticator = Authenticator(
            dependencies = dependencies.authenticator(
                passwordCredentialsStorage = PasswordCredentialsStorage(
                    dependencies = dependencies.passwordCredentialsStorage(),
                ),
            ),
        ),
    )

    val server = embeddedServer(
        factory = CIO,
        port = dependencies.uiServerPort,
    ) {
        bAgentModule(
            dependencies = rootDependencies,
        )
    }

    server.start()

    scope.launch {
        try {
            awaitCancellation()
        } finally {
            server.stop()
        }
    }
}
