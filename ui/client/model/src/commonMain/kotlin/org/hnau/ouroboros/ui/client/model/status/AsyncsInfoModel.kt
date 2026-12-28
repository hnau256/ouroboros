package org.hnau.ouroboros.ui.client.model.status

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.ouroboros.ui.client.model.asyncs.AsyncsOpener
import org.hnau.ouroboros.ui.common.LoggedState

class AsyncsInfoModel(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val asyncsOpener: AsyncsOpener

        val loggedState: LoggedState
    }

    val asyncsCount: StateFlow<Int> = dependencies
        .loggedState
        .asyncs
        .active
        .state
        .mapState(scope) { asyncs ->
            asyncs.size
        }

    fun openAsyncs() {
        dependencies.asyncsOpener.openAsyncs()
    }
}
