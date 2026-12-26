package org.hnau.ouroboros.ui.client.android

import kotlinx.io.files.Path
import org.hnau.commons.app.model.app.RootModelFactory
import org.hnau.commons.app.model.file.File
import org.hnau.commons.app.projector.app.AppActivity
import org.hnau.commons.app.projector.app.RootProjectorFactory
import org.hnau.ouroboros.ui.client.app.OuroborosRootProjectorFactory
import org.hnau.ouroboros.ui.client.app.createOuroborosRootModelFactory
import org.hnau.ouroboros.ui.client.model.InitializeModel
import org.hnau.ouroboros.ui.client.projector.InitializeProjector

class OuroborosActivity : AppActivity<InitializeModel.Skeleton, InitializeModel, InitializeProjector>() {

    override fun createRootModelFactory(): RootModelFactory<InitializeModel.Skeleton, InitializeModel> =
        createOuroborosRootModelFactory(
            appFilesDir = filesDir
                .absolutePath
                .let(::Path)
                .let(::File),
        )

    override fun createRootProjectorFactory(): RootProjectorFactory<InitializeModel, InitializeProjector> =
        OuroborosRootProjectorFactory
}
