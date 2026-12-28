package org.hnau.ouroboros.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.projector.uikit.state.LoadableContent
import org.hnau.commons.app.projector.uikit.transition.TransitionSpec
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Loadable
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.map
import org.hnau.ouroboros.ui.client.model.ConnectedModel

class ConnectedProjector(
    scope: CoroutineScope,
    model: ConnectedModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings

        fun identified(
            strings: IdentifiedProjector.Strings,
        ): IdentifiedProjector.Dependencies
    }

    data class Strings(
        val appName: String = "Ouroboros",
        val connecting: String = "Подключение…",
        val identified: IdentifiedProjector.Strings = IdentifiedProjector.Strings(),
    )

    private val identified: StateFlow<Loadable<IdentifiedProjector>> = model
        .identified
        .mapWithScope(scope) { scope, identifiedOrLoading ->
            identifiedOrLoading.map { identified ->
                IdentifiedProjector(
                    scope = scope,
                    model = identified,
                    dependencies = dependencies.identified(
                        strings = dependencies.strings.identified,
                    ),
                )
            }
        }

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        identified
            .collectAsState()
            .value
            .LoadableContent(
                modifier = Modifier.fillMaxSize(),
                transitionSpec = TransitionSpec.crossfade(),
                loadingContent = {
                    MessageScreen(
                        contentPadding = contentPadding,
                        title = dependencies.strings.appName,
                        lines = listOf(dependencies.strings.connecting),
                    )
                },
            ) { identified ->
                identified.Content(
                    contentPadding = contentPadding,
                )
            }
    }
}
