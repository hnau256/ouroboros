package org.hnau.ouroboros.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.projector.uikit.bubble.BubblesShower
import org.hnau.commons.app.projector.uikit.state.LoadableContent
import org.hnau.commons.app.projector.uikit.transition.TransitionSpec
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Loadable
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.map
import org.hnau.ouroboros.ui.client.model.InitializeModel

class InitializeProjector(
    scope: CoroutineScope,
    model: InitializeModel,
    private val dependencies: Dependencies,
) {

    @Pipe(fromArguments = true)
    interface Dependencies {

        val strings: Strings

        val bubblesShower: BubblesShower

        fun addressFork(
            strings: AddressForkProjector.Strings,
        ): AddressForkProjector.Dependencies

        companion object
    }

    data class Strings(
        val appName: String = "Ouroboros",
        val initializing: String = "Загрузка настроек…",
        val addressFork: AddressForkProjector.Strings = AddressForkProjector.Strings(),
    )

    private val state: StateFlow<Loadable<AddressForkProjector>> = model
        .state
        .mapWithScope(scope) { scope, addressForkOrLoading ->
            addressForkOrLoading.map { addressForkModel ->
                AddressForkProjector(
                    scope = scope,
                    model = addressForkModel,
                    dependencies = dependencies.addressFork(
                        strings = dependencies.strings.addressFork,
                    ),
                )
            }
        }

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        state
            .collectAsState()
            .value
            .LoadableContent(
                modifier = Modifier.fillMaxSize(),
                transitionSpec = TransitionSpec.crossfade(),
                loadingContent = {
                    MessageScreen(
                        contentPadding = contentPadding,
                        title = dependencies.strings.appName,
                        lines = listOf(dependencies.strings.initializing),
                    )
                },
            ) { addressFork ->
                addressFork.Content(
                    contentPadding = contentPadding,
                )
            }
    }
}
