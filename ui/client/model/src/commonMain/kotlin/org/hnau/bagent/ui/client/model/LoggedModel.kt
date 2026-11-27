package org.hnau.bagent.ui.client.model

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import org.hnau.bagent.ui.client.model.utils.RemoteCallError
import org.hnau.bagent.ui.client.model.utils.toRemoteCallResult
import org.hnau.bagent.ui.common.LoggedState
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrInProgressIfExecuting
import org.hnau.remotestate.client.invokeCatching

class LoggedModel(
    scope: CoroutineScope,
    private val state: LoggedState,
) {

    private val errorsChannel: Channel<RemoteCallError<Nothing>> = Channel(Channel.UNLIMITED)

    val errors: Flow<RemoteCallError<Nothing>> = errorsChannel.receiveAsFlow()

    val logout: StateFlow<ActionOrElse<Unit, CancelOrInProgress.InProgress>> =
        actionOrInProgressIfExecuting(scope) {
            state
                .logout
                .invokeCatching()
                .toRemoteCallResult()
                .onLeft(errorsChannel::trySend)
        }
}
