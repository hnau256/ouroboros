package org.hnau.ouroboros.ui.client.model

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import org.hnau.remotestate.client.invokeCatching
import org.hnau.remotestate.common.RemoteFunction

internal suspend fun <A, R> RemoteFunction<A, R>.invokeCatching(
    argument: A,
    networkErrorShower: NetworkErrorShower,
): Option<R> = invokeCatching(argument).fold(
    ifLeft = { error ->
        networkErrorShower.show(error)
        None
    },
    ifRight = ::Some,
)

internal suspend fun <R> RemoteFunction<Unit, R>.invokeCatching(
    networkErrorShower: NetworkErrorShower,
): Option<R> = invokeCatching(Unit, networkErrorShower)
