package org.hnau.bagent.ui.client.app

import androidx.compose.ui.unit.dp
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.WebSockets
import org.hnau.commons.app.projector.app.launchDesktopApplication
import org.hnau.bagent.ui.common.InstallationId
import java.io.File
import kotlin.uuid.Uuid

fun main() {
    launchDesktopApplication(
        title = "BAgent",
        windowWidth = 480.dp,
        windowHeight = 720.dp,
        rootModelFactory = createBAgentRootModelFactory(
            httpClient = HttpClient(CIO) {
                install(WebSockets)
            },
            serverUrl = System.getenv("BAGENT_SERVER_URL") ?: "ws://localhost:42759",
        ),
        rootProjectorFactory = createBAgentRootProjectorFactory(
            installationId = loadOrCreateInstallationId(
                file = File("installation_id"),
            ),
        ),
    )
}

private fun loadOrCreateInstallationId(
    file: File,
): InstallationId = file
    .takeIf(File::exists)
    ?.readText()
    ?.trim()
    ?.let(Uuid::parseOrNull)
    ?.let(::InstallationId)
    ?: InstallationId.new().also { installationId ->
        file.writeText(installationId.uuid.toString())
    }
