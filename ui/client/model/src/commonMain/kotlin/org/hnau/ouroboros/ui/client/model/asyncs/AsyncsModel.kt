package org.hnau.ouroboros.ui.client.model.asyncs

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.ui.common.AsyncsState

class AsyncsModel(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val asyncsState: AsyncsState
    }

    data class Async(
        val toolId: ToolId,
        val description: MarkDown,
        val arguments: MarkDown,
    )

    val asyncs: StateFlow<List<Async>> = dependencies
        .asyncsState
        .active
        .state
        .mapState(scope) { asyncs ->
            asyncs.map { async ->
                Async(
                    toolId = async.toolId,
                    description = async.description,
                    arguments = async.arguments,
                )
            }
        }

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}
