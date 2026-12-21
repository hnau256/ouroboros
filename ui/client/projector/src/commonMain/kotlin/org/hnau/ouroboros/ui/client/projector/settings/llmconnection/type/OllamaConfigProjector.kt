package org.hnau.ouroboros.ui.client.projector.settings.llmconnection.type

import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider.type.OllamaConfigModel
import org.hnau.ouroboros.ui.client.projector.Localization

class OllamaConfigProjector(
    scope: CoroutineScope,
    dependencies: Dependencies,
    model: OllamaConfigModel,
) {

    @Pipe
    interface Dependencies {

        val localization: Localization
    }

    @Composable
    fun Content() {

    }
}