@file:UseSerializers(
    EitherSerializer::class,
)

package org.hnau.bagent.ui.common

import arrow.core.Either
import arrow.core.serialization.EitherSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import org.hnau.remotestate.RemoteState

@Serializable
data class RootState(
    val state: RemoteState<Either<LogoutedState, LoggedState>>,
)