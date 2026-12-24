package org.hnau.ouroboros.ui.client.app

import androidx.compose.ui.unit.dp
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.WebSockets
import kotlinx.io.files.Path
import org.hnau.commons.app.model.file.File
import org.hnau.commons.app.projector.app.launchDesktopApplication

fun main() {
    launchDesktopApplication(
        title = "Ouroboros",
        windowWidth = 480.dp,
        windowHeight = 720.dp,
        rootModelFactory = createOuroborosRootModelFactory(
            appFilesDir = File(Path("")),
            httpClient = HttpClient(CIO) {
                install(WebSockets)
            },
            serverUrl = System.getenv("OUROBOROS_SERVER_URL") ?: "ws://localhost:42759",
        ),
        rootProjectorFactory = OuroborosRootProjectorFactory,
    )
}
