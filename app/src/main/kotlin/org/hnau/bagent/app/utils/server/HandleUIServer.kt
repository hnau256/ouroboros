package org.hnau.bagent.app.utils.server

import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import org.hnau.bagent.db.UsersStorage
import org.hnau.bagent.ui.common.UIConstants
import org.hnau.bagent.ui.server.bAgentApiModule
import org.hnau.commons.gen.pipe.annotations.Pipe

@Pipe
interface HandleUIServerDependencies {

    val usersStorage: UsersStorage

}

fun handleUIServer(
    scope: CoroutineScope,
    dependencies: HandleUIServerDependencies,
) {

    val server = embeddedServer(
        factory = CIO,
        port = UIConstants.port,
    ) {
        bAgentApiModule(
            usersStorage = dependencies.usersStorage,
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