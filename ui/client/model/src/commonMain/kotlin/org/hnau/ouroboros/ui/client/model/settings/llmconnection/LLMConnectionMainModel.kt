package org.hnau.ouroboros.ui.client.model.settings.llmconnection

import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe

class LLMConnectionMainModel(
    scope: CoroutineScope,
    skeleton: Skeleton,
    dependencies: Dependencies,
    openProviderConfig: () -> Unit,
) {

    @Pipe
    interface Dependencies

    @Serializable
    /*data*/ class Skeleton(

    )

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}