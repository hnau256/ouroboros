package org.hnau.ouroboros.app.utils.server

import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.db.PasswordCredentialsStorage
import org.hnau.ouroboros.db.SessionsStorage
import org.hnau.ouroboros.ui.server.auth.Authenticator
import org.hnau.ouroboros.ui.server.ouroborosModule
import org.hnau.ouroboros.ui.server.presenter.RootPresenter

@Pipe
internal interface HandleUIServerDependencies {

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

internal suspend fun handleUIServer(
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
        ouroborosModule(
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
