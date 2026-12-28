package org.hnau.ouroboros.ui.client.model.asyncs

import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.stick
import org.hnau.commons.kotlin.coroutines.flow.state.stickNotNull
import org.hnau.ouroboros.processor.api.async.AsyncLaunchId
import org.hnau.ouroboros.ui.common.AsyncState
import org.hnau.ouroboros.ui.common.AsyncsState

class AsyncsModel(
    private val scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val asyncsState: AsyncsState
    }

    val asyncs: StateFlow<StateFlow<NonEmptyList<KeyValue<AsyncLaunchId, AsyncState>>>?> =
        dependencies
            .asyncsState
            .active
            .state
            .mapState(
                scope = scope,
            ) { asyncsOrEmpty ->
                asyncsOrEmpty
                    .map { (val id = key, val async = value) ->
                        KeyValue(id, async)
                    }
                    .toNonEmptyListOrNull()
            }
            .stickNotNull(
                scope = scope,
            )

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}
