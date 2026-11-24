package org.hnau.bagent.ui.client.app

import androidx.compose.ui.unit.dp
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.WebSockets
import org.hnau.bagent.ui.client.model.RootModel
import org.hnau.bagent.ui.client.model.impl
import org.hnau.commons.app.projector.app.launchDesktopApplication
import org.hnau.remotestate.SessionId
import java.io.File
import kotlin.uuid.Uuid

fun main() {
    launchDesktopApplication(
        title = "BAgent",
        windowWidth = 480.dp,
        windowHeight = 720.dp,
        rootModelFactory = createBAgentRootModelFactory(
            dependencies = RootModel.Dependencies.impl(
                httpClient = HttpClient(CIO) {
                    install(WebSockets)
                },
                serverUrl = System.getenv("BAGENT_SERVER_URL") ?: "ws://localhost:42759",
                sessionId = loadOrCreateSessionId(
                    file = File("session_id"),
                ),
            ),
        ),
        rootProjectorFactory = BAgentRootProjectorFactory,
    )
}

private fun loadOrCreateSessionId(
    file: File,
): SessionId = file
    .takeIf(File::exists)
    ?.readText()
    ?.trim()
    ?.let(Uuid::parseOrNull)
    ?.let(::SessionId)
    ?: SessionId.new().also { sessionId ->
        file.writeText(sessionId.uuid.toString())
    }
