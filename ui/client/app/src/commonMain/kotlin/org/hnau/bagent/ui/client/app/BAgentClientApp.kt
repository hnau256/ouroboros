package org.hnau.bagent.ui.client.app

import org.hnau.bagent.ui.client.model.RootModel
import org.hnau.bagent.ui.client.projector.Localization
import org.hnau.bagent.ui.client.projector.RootProjector
import org.hnau.bagent.ui.client.projector.impl
import org.hnau.commons.app.model.app.RootModelFactory
import org.hnau.commons.app.model.theme.color.Hue
import org.hnau.commons.app.projector.app.RootProjectorFactory

fun createBAgentRootModelFactory(
    dependencies: RootModel.Dependencies,
): RootModelFactory<RootModel.Skeleton, RootModel> = RootModelFactory(
    skeletonSerializer = RootModel.Skeleton.serializer(),
    createDefaultSkeleton = { RootModel.Skeleton() },
    createRootModel = { scope, skeleton ->
        RootModel(
            scope = scope,
            dependencies = dependencies,
            skeleton = skeleton,
        )
    },
    extractGoBackHandler = RootModel::goBackHandler,
)

val BAgentRootProjectorFactory: RootProjectorFactory<RootModel, RootProjector> = RootProjectorFactory(
    fallbackHue = Hue(200),
    createRootProjector = { scope, model ->
        RootProjector(
            scope = scope,
            model = model,
            dependencies = RootProjector.Dependencies.impl(
                localization = Localization.default,
            ),
        )
    },
    content = { rootProjector, contentPadding ->
        rootProjector.Content(
            contentPadding = contentPadding,
        )
    },
)
