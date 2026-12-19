@file:UseSerializers(
    EitherSerializer::class,
)

package org.hnau.ouroboros.ui.common

import arrow.core.Either
import arrow.core.serialization.EitherSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.remotestate.common.RemoteFunction
import org.hnau.remotestate.common.RemoteState

@Serializable
data class RootState(
    val phase: RemoteState<Phase>,
) {

    @Fold
    @Serializable
    sealed interface Phase {

        @Serializable
        @SerialName("unidentified")
        data class Unidentified(
            val identify: RemoteFunction<InstallationId, Unit>,
        ) : Phase

        @Serializable
        @SerialName("identified")
        data class Identified(
            val state: RemoteState<Either<LogoutedState, LoggedState>>,
        ) : Phase
    }

    companion object {

        const val path: String = "/remote"
    }
}
