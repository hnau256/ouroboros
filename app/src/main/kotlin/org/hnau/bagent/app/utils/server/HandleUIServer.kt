package org.hnau.bagent.app.utils.server

import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import org.hnau.bagent.db.PasswordCredentialsStorage
import org.hnau.bagent.db.SessionsStorage
import org.hnau.bagent.ui.common.UIConstants
import org.hnau.bagent.ui.server.auth.Authenticator
import org.hnau.bagent.ui.server.bAgentApiModule
import org.hnau.commons.gen.pipe.annotations.Pipe

@Pipe
interface HandleUIServerDependencies {

    fun sessionsStorage(): SessionsStorage.Dependencies

    fun passwordCredentialsStorage(): PasswordCredentialsStorage.Dependencies

    fun authenticator(
        sessionsStorage: SessionsStorage,
        passwordCredentialsStorage: PasswordCredentialsStorage,
    ): Authenticator.Dependencies
}

suspend fun handleUIServer(
    scope: CoroutineScope,
    dependencies: HandleUIServerDependencies,
) {

    val authenticator = Authenticator(
        dependencies = dependencies.authenticator(
            sessionsStorage = SessionsStorage.create(
                dependencies = dependencies.sessionsStorage(),
            ),
            passwordCredentialsStorage = PasswordCredentialsStorage(
                dependencies = dependencies.passwordCredentialsStorage(),
            ),
        ),
    )

    val server = embeddedServer(
        factory = CIO,
        port = UIConstants.port,
    ) {
        bAgentApiModule(
            authenticator = authenticator,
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