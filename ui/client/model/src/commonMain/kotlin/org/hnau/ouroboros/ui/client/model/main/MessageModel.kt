package org.hnau.ouroboros.ui.client.model.main

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrInProgressIfExecuting
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.ui.client.model.NetworkErrorShower
import org.hnau.ouroboros.ui.client.model.invokeCatching
import org.hnau.ouroboros.ui.common.LoggedState

class MessageModel(
    scope: CoroutineScope,
    dependencies: Dependencies,
    private val skeleton: Skeleton,
) {

    @Pipe
    interface Dependencies {

        val loggedState: LoggedState

        val networkErrorShower: NetworkErrorShower
    }

    @Serializable
    data class Skeleton(
        val input: MutableStateFlow<String> = "".toMutableStateFlowAsInitial(),
    )

    val input: MutableStateFlow<String>
        get() = skeleton.input

    val sendOrInProgressOrDisabled: StateFlow<ActionOrElse<Unit, CancelOrInProgress.InProgress>?> =
        input
            .mapState(
                scope = scope,
            ) { inputOrEmpty ->
                inputOrEmpty
                    .trim()
                    .takeIf(String::isNotEmpty)
            }
            .flatMapWithScope(scope) { scope, inputOrNull ->
                inputOrNull.foldNullable(
                    ifNull = { null.toMutableStateFlowAsInitial() },
                    ifNotNull = { input ->
                        actionOrInProgressIfExecuting(scope) {
                            dependencies
                                .loggedState
                                .messages
                                .sendMessage
                                .invokeCatching(
                                    argument = input,
                                    networkErrorShower = dependencies.networkErrorShower,
                                )
                                .onSome { skeleton.input.value = "" }
                        }
                    }
                )

            }
}