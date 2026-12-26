package org.hnau.ouroboros.ui.client.app

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.WebSockets
import org.hnau.commons.app.model.app.RootModelFactory
import org.hnau.commons.app.model.file.File
import org.hnau.commons.app.model.file.plus
import org.hnau.commons.app.model.preferences.impl.FileBasedPreferences
import org.hnau.commons.app.model.theme.color.Hue
import org.hnau.commons.app.projector.app.RootProjectorFactory
import org.hnau.ouroboros.ui.client.model.InitializeModel
import org.hnau.ouroboros.ui.client.model.impl
import org.hnau.ouroboros.ui.client.projector.InitializeProjector
import org.hnau.ouroboros.ui.client.projector.Localization
import org.hnau.ouroboros.ui.client.projector.impl

fun createOuroborosRootModelFactory(
    appFilesDir: File,
): RootModelFactory<InitializeModel.Skeleton, InitializeModel> = RootModelFactory(
    skeletonSerializer = InitializeModel.Skeleton.serializer(),
    createDefaultSkeleton = { InitializeModel.Skeleton() },
    createRootModel = { scope, skeleton ->
        InitializeModel(
            scope = scope,
            dependencies = InitializeModel.Dependencies.impl(
                httpClient = HttpClient(CIO) {
                    install(WebSockets)
                },
                preferencesFactory = FileBasedPreferences.Factory(
                    preferencesFile = appFilesDir + "preferences.txt",
                ),
            ),
            skeleton = skeleton,
        )
    },
    extractGoBackHandler = InitializeModel::goBackHandler,
)

val OuroborosRootProjectorFactory: RootProjectorFactory<InitializeModel, InitializeProjector> = RootProjectorFactory(
    fallbackHue = Hue(135),
    createRootProjector = { scope, model, appUIContext ->
        InitializeProjector(
            scope = scope,
            model = model,
            dependencies = InitializeProjector.Dependencies.impl(
                localization = Localization.default,
                bubblesShower = appUIContext.bubblesShower,
            ),
        )
    },
    content = { rootProjector, contentPadding ->
        rootProjector.Content(
            contentPadding = contentPadding,
        )
    },
)
