package org.hnau.ouroboros.ui.client.android

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.WebSockets
import kotlinx.io.files.Path
import org.hnau.commons.app.model.app.RootModelFactory
import org.hnau.commons.app.model.file.File
import org.hnau.commons.app.projector.app.AppActivity
import org.hnau.commons.app.projector.app.RootProjectorFactory
import org.hnau.ouroboros.ui.client.app.OuroborosRootProjectorFactory
import org.hnau.ouroboros.ui.client.app.createOuroborosRootModelFactory
import org.hnau.ouroboros.ui.client.model.RootModel
import org.hnau.ouroboros.ui.client.projector.RootProjector

class OuroborosActivity : AppActivity<RootModel.Skeleton, RootModel, RootProjector>() {

    override fun createRootModelFactory(): RootModelFactory<RootModel.Skeleton, RootModel> =
        createOuroborosRootModelFactory(
            appFilesDir = filesDir
                .absolutePath
                .let(::Path)
                .let(::File),
            httpClient = HttpClient(CIO) {
                install(WebSockets)
            },
            serverUrl = getString(R.string.server_url),
        )

    override fun createRootProjectorFactory(): RootProjectorFactory<RootModel, RootProjector> =
        OuroborosRootProjectorFactory
}
