package org.hnau.ouroboros.ui.client.app

import androidx.compose.ui.unit.dp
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
        ),
        rootProjectorFactory = OuroborosRootProjectorFactory,
    )
}
