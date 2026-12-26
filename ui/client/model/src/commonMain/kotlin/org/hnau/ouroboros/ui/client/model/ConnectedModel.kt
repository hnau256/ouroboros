package org.hnau.ouroboros.ui.client.model

import arrow.core.Either
import arrow.core.some
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.preferences.Preferences
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Loadable
import org.hnau.commons.kotlin.LoadableStateFlow
import org.hnau.commons.kotlin.coroutines.flow.state.derivedStateFlowOf
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.fold
import org.hnau.commons.kotlin.getOrInit
import org.hnau.commons.kotlin.it
import org.hnau.commons.kotlin.map
import org.hnau.commons.kotlin.toAccessor
import org.hnau.ouroboros.ui.common.InstallationId
import org.hnau.ouroboros.ui.common.LoggedState
import org.hnau.ouroboros.ui.common.LogoutedState
import org.hnau.ouroboros.ui.common.RootState
import org.hnau.ouroboros.ui.common.fold
import org.hnau.remotestate.common.RemoteState

class ConnectedModel(
    scope: CoroutineScope,
    root: RootState,
    private val dependencies: Dependencies,
    private val skeleton: Skeleton,
) {

    @Pipe
    interface Dependencies {

        val preferences: Preferences

        val networkErrorShower: NetworkErrorShower

        fun identified(
            state: RemoteState<Either<LogoutedState, LoggedState>>,
        ): IdentifiedModel.Dependencies
    }

    @Serializable
    data class Skeleton(
        var identified: IdentifiedModel.Skeleton? = null,
    )

    val identified: StateFlow<Loadable<IdentifiedModel>> = LoadableStateFlow(scope) {
        val installationId = dependencies.preferences.ensureInstallationId()
        root
            .phase
            .state
            .mapNotNull { phase ->
                phase.fold(
                    ifUnidentified = { identify ->
                        identify.invokeCatching(
                            argument = installationId,
                            networkErrorShower = dependencies.networkErrorShower,
                        )
                        null
                    },
                    ifIdentified = ::it,
                )
            }
            .first()
    }
        .mapWithScope(scope) { scope, identifiedOrLoading ->
            identifiedOrLoading.map { identified ->
                IdentifiedModel(
                    scope = scope,
                    dependencies = dependencies.identified(
                        state = identified,
                    ),
                    skeleton = skeleton::identified
                        .toAccessor()
                        .getOrInit { IdentifiedModel.Skeleton() },
                )
            }
        }

    val goBackHandler: GoBackHandler = derivedStateFlowOf(scope) {
        identified.state.fold(
            ifLoading = { null },
            ifReady = { it.goBackHandler.state },
        )
    }

    private companion object {

        private const val installationIdKey: String = "installation_id"

        private suspend fun Preferences.ensureInstallationId(): InstallationId {
            val preference = this[installationIdKey]
            val existing = preference
                .value
                .value
                .getOrNull()
                ?.let(InstallationId::tryCreate)

            if (existing != null) {
                return existing
            }

            val newInstallationId = InstallationId.new()
            preference.update(
                newInstallationId.uuid.toString().some(),
            )
            return newInstallationId
        }
    }
}
