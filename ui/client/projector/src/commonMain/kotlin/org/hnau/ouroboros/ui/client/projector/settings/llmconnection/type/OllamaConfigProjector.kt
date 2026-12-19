package org.hnau.ouroboros.ui.client.projector.settings.llmconnection.type

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import org.hnau.ouroboros.ui.client.model.settings.llmconfig.LLMConnectionConfigModel
import org.hnau.ouroboros.ui.client.model.settings.llmconfig.type.OllamaConfigModel
import org.hnau.ouroboros.ui.client.projector.Localization
import org.hnau.commons.app.projector.fractal.SElements
import org.hnau.commons.gen.pipe.annotations.Pipe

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