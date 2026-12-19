package org.hnau.ouroboros.ui.client.app

import io.ktor.client.HttpClient
import org.hnau.ouroboros.ui.client.model.RootModel
import org.hnau.ouroboros.ui.client.model.impl
import org.hnau.ouroboros.ui.client.projector.Localization
import org.hnau.ouroboros.ui.client.projector.RootProjector
import org.hnau.ouroboros.ui.client.projector.impl
import org.hnau.ouroboros.ui.common.InstallationId
import org.hnau.commons.app.model.app.RootModelFactory
import org.hnau.commons.app.model.theme.color.Hue
import org.hnau.commons.app.projector.app.RootProjectorFactory

fun createOuroborosRootModelFactory(
    httpClient: HttpClient,
    serverUrl: String,
    installationId: InstallationId,
): RootModelFactory<RootModel.Skeleton, RootModel> = RootModelFactory(
    skeletonSerializer = RootModel.Skeleton.serializer(),
    createDefaultSkeleton = { RootModel.Skeleton() },
    createRootModel = { scope, skeleton ->
        RootModel(
            scope = scope,
            dependencies = RootModel.Dependencies.impl(
                httpClient = httpClient,
                serverUrl = serverUrl,
                installationId = installationId,
            ),
            skeleton = skeleton,
        )
    },
    extractGoBackHandler = RootModel::goBackHandler,
)

val OuroborosRootProjectorFactory: RootProjectorFactory<RootModel, RootProjector> = RootProjectorFactory(
    fallbackHue = Hue(135),
    createRootProjector = { scope, model, appUIContext ->
        RootProjector(
            scope = scope,
            model = model,
            dependencies = RootProjector.Dependencies.impl(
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
