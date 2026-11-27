package org.hnau.bagent.ui.client.app

import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.builtins.serializer
import org.hnau.bagent.ui.client.projector.Localization
import org.hnau.bagent.ui.client.projector.RootProjector
import org.hnau.bagent.ui.client.projector.impl
import org.hnau.bagent.ui.common.InstallationId
import org.hnau.bagent.ui.common.RootState
import org.hnau.commons.app.model.app.RootModelFactory
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.app.model.theme.color.Hue
import org.hnau.commons.app.projector.app.RootProjectorFactory
import org.hnau.remotestate.client.RemoteConnectionState
import org.hnau.remotestate.client.connectRemoteState

typealias BAgentConnection = StateFlow<RemoteConnectionState<RootState>>

fun createBAgentRootModelFactory(
    httpClient: HttpClient,
    serverUrl: String,
): RootModelFactory<Unit, BAgentConnection> = RootModelFactory(
    skeletonSerializer = Unit.serializer(),
    createDefaultSkeleton = {},
    createRootModel = { scope, _ ->
        httpClient.connectRemoteState(
            scope = scope,
            url = serverUrl + RootState.path,
            serializer = RootState.serializer(),
        )
    },
    extractGoBackHandler = { NeverGoBackHandler },
)

fun createBAgentRootProjectorFactory(
    installationId: InstallationId,
): RootProjectorFactory<BAgentConnection, RootProjector> = RootProjectorFactory(
    fallbackHue = Hue(135),
    createRootProjector = { scope, connection, appUIContext ->
        RootProjector(
            scope = scope,
            connection = connection,
            dependencies = RootProjector.Dependencies.impl(
                localization = Localization.default,
                installationId = installationId,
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
