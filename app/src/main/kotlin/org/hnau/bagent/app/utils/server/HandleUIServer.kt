package org.hnau.bagent.app.utils.server

import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import org.hnau.bagent.db.PasswordCredentialsStorage
import org.hnau.bagent.db.InstallationsStorage
import org.hnau.bagent.ui.server.auth.Authenticator
import org.hnau.bagent.ui.server.bAgentModule
import org.hnau.bagent.ui.server.model.RootModel
import org.hnau.commons.gen.pipe.annotations.Pipe

@Pipe
interface HandleUIServerDependencies {

    val uiServerPort: Int

    fun installationsStorage(): InstallationsStorage.Dependencies

    fun passwordCredentialsStorage(): PasswordCredentialsStorage.Dependencies

    fun authenticator(
        passwordCredentialsStorage: PasswordCredentialsStorage,
    ): Authenticator.Dependencies

    fun root(
        installationsStorage: InstallationsStorage,
        authenticator: Authenticator,
    ): RootModel.Dependencies
}

suspend fun handleUIServer(
    scope: CoroutineScope,
    dependencies: HandleUIServerDependencies,
) {

    val rootDependencies = dependencies.root(
        installationsStorage = InstallationsStorage.create(
            dependencies = dependencies.installationsStorage(),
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
