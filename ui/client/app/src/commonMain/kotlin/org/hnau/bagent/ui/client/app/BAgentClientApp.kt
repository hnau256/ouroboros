package org.hnau.bagent.ui.client.app

import io.ktor.client.HttpClient
import org.hnau.bagent.ui.client.model.RootModel
import org.hnau.bagent.ui.client.model.impl
import org.hnau.bagent.ui.client.projector.Localization
import org.hnau.bagent.ui.client.projector.RootProjector
import org.hnau.bagent.ui.client.projector.impl
import org.hnau.bagent.ui.common.InstallationId
import org.hnau.commons.app.model.app.RootModelFactory
import org.hnau.commons.app.model.theme.color.Hue
import org.hnau.commons.app.projector.app.RootProjectorFactory

fun createBAgentRootModelFactory(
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

val BAgentRootProjectorFactory: RootProjectorFactory<RootModel, RootProjector> = RootProjectorFactory(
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
