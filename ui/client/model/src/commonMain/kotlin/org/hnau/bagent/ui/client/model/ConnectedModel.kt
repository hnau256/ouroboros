package org.hnau.bagent.ui.client.model

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.serialization.Serializable
import org.hnau.bagent.ui.common.InstallationId
import org.hnau.bagent.ui.common.RootState
import org.hnau.bagent.ui.common.fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Loadable
import org.hnau.commons.kotlin.LoadableStateFlow
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.getOrInit
import org.hnau.commons.kotlin.it
import org.hnau.commons.kotlin.map
import org.hnau.commons.kotlin.toAccessor
import org.hnau.remotestate.client.invokeCatching

class ConnectedModel(
    scope: CoroutineScope,
    root: RootState,
    private val dependencies: Dependencies,
    private val skeleton: Skeleton,
) {

    @Pipe
    interface Dependencies {

        val installationId: InstallationId
    }

    @Serializable
    data class Skeleton(
        var identified: IdentifiedModel.Skeleton? = null,
    )

    val identified: StateFlow<Loadable<IdentifiedModel>> = LoadableStateFlow(scope) {
        root
            .phase
            .state
            .mapNotNull { phase ->
                phase.fold(
                    ifUnidentified = { identify ->
                        identify.invokeCatching(dependencies.installationId)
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
                    state = identified,
                    skeleton = skeleton::identified
                        .toAccessor()
                        .getOrInit { IdentifiedModel.Skeleton() },
                )
            }
        }
}
