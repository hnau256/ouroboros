package org.hnau.ouroboros.ui.client.app

import androidx.compose.ui.unit.dp
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.WebSockets
import org.hnau.commons.app.projector.app.launchDesktopApplication
import org.hnau.ouroboros.ui.common.InstallationId
import java.io.File
import kotlin.uuid.Uuid

fun main() {
    launchDesktopApplication(
        title = "Ouroboros",
        windowWidth = 480.dp,
        windowHeight = 720.dp,
        rootModelFactory = createOuroborosRootModelFactory(
            httpClient = HttpClient(CIO) {
                install(WebSockets)
            },
            serverUrl = System.getenv("OUROBOROS_SERVER_URL") ?: "ws://localhost:42759",
            installationId = loadOrCreateInstallationId(
                file = File("installation_id"),
            ),
        ),
        rootProjectorFactory = OuroborosRootProjectorFactory,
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
