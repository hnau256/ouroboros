package org.hnau.ouroboros.ui.client.model

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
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
import org.hnau.commons.kotlin.map
import org.hnau.commons.kotlin.toAccessor

class InitializeModel(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
    private val skeleton: Skeleton,
) {

    @Pipe(fromArguments = true)
    interface Dependencies {

        val preferencesFactory: Preferences.Factory

        fun addressFork(
            preferences: Preferences,
        ): AddressForkModel.Dependencies

        companion object
    }

    @Serializable
    data class Skeleton(
        var addressFork: AddressForkModel.Skeleton? = null,
    )

    private val preferences: StateFlow<Loadable<Preferences>> = LoadableStateFlow(
        scope = scope,
    ) {
        dependencies
            .preferencesFactory
            .createPreferences(scope = scope)
    }

    val state: StateFlow<Loadable<AddressForkModel>> = preferences
        .mapWithScope(scope) { scope, preferencesOrLoading ->
            preferencesOrLoading.map { preferences ->
                AddressForkModel(
                    scope = scope,
                    skeleton = skeleton::addressFork
                        .toAccessor()
                        .getOrInit { AddressForkModel.Skeleton() },
                    dependencies = dependencies.addressFork(
                        preferences = preferences,
                    ),
                )
            }
        }

    val goBackHandler: GoBackHandler = derivedStateFlowOf(scope) {
        state.state.fold(
            ifLoading = { null },
            ifReady = { it.goBackHandler.state },
        )
    }
}
