package org.hnau.ouroboros.ui.client.model.settings.llmconnection.main

import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.dto.llm.ModelId
import org.hnau.ouroboros.ui.common.LLMConnectionConfigState

class LLMConnectionModelsModel(
    scope: CoroutineScope,
    dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val connection: LLMConnectionConfigState.Connection

        val models: List<ModelId>
    }
}