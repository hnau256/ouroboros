package org.hnau.ouroboros.ui.client.model.asyncs

import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.processor.api.async.AsyncLaunchId
import org.hnau.ouroboros.ui.common.AsyncState
import org.hnau.ouroboros.ui.common.AsyncsState

class AsyncsModel(
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val asyncsState: AsyncsState
    }

    val asyncs: StateFlow<Map<AsyncLaunchId, AsyncState>>
        get() = dependencies.asyncsState.active.state

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}
