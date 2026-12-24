package org.hnau.ouroboros.ui.client.app

import io.ktor.client.HttpClient
import kotlinx.io.buffered
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlin.uuid.Uuid
import org.hnau.commons.app.model.app.RootModelFactory
import org.hnau.commons.app.model.file.File
import org.hnau.commons.app.model.file.exists
import org.hnau.commons.app.model.file.mkDirs
import org.hnau.commons.app.model.file.parent
import org.hnau.commons.app.model.file.plus
import org.hnau.commons.app.model.file.sink
import org.hnau.commons.app.model.file.source
import org.hnau.commons.app.model.theme.color.Hue
import org.hnau.commons.app.projector.app.RootProjectorFactory
import org.hnau.ouroboros.ui.client.model.RootModel
import org.hnau.ouroboros.ui.client.model.impl
import org.hnau.ouroboros.ui.client.projector.Localization
import org.hnau.ouroboros.ui.client.projector.RootProjector
import org.hnau.ouroboros.ui.client.projector.impl
import org.hnau.ouroboros.ui.common.InstallationId

fun createOuroborosRootModelFactory(
    appFilesDir: File,
    httpClient: HttpClient,
    serverUrl: String,
): RootModelFactory<RootModel.Skeleton, RootModel> = RootModelFactory(
    skeletonSerializer = RootModel.Skeleton.serializer(),
    createDefaultSkeleton = { RootModel.Skeleton() },
    createRootModel = { scope, skeleton ->
        RootModel(
            scope = scope,
            dependencies = RootModel.Dependencies.impl(
                httpClient = httpClient,
                serverUrl = serverUrl,
                installationId = loadOrCreateInstallationId(
                    file = appFilesDir + "installation_id",
                ),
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

private fun loadOrCreateInstallationId(
    file: File,
): InstallationId = file
    .takeIf(File::exists)
    ?.source()
    ?.buffered()
    ?.use { source -> source.readString() }
    ?.trim()
    ?.let(Uuid::parseOrNull)
    ?.let(::InstallationId)
    ?: InstallationId.new().also { installationId ->
        file
            .apply { parent?.mkDirs() }
            .sink()
            .buffered()
            .use { sink -> sink.writeString(installationId.uuid.toString()) }
    }
