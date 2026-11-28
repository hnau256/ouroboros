@file:UseSerializers(
    MutableStateFlowSerializer::class,
)

package org.hnau.bagent.ui.server.model

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import org.hnau.bagent.db.InstallationIdHash
import org.hnau.bagent.db.UserStorage
import org.hnau.bagent.db.UsersStorage
import org.hnau.bagent.dto.user.UserId
import org.hnau.bagent.ui.common.InstallationId
import org.hnau.bagent.ui.common.LoggedState
import org.hnau.bagent.ui.common.LogoutedState
import org.hnau.bagent.ui.common.RootState
import org.hnau.bagent.ui.common.auth.Credentials
import org.hnau.bagent.ui.server.auth.Authenticator
import org.hnau.bagent.ui.server.auth.hash
import org.hnau.bagent.ui.server.utils.SavedSkeletons
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.foldNullable
import org.hnau.commons.kotlin.serialization.MutableStateFlowSerializer
import org.hnau.remotestate.common.RemoteState
import org.hnau.remotestate.common.toRemoteState

class RootModel(
    private val scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val usersStorage: UsersStorage

        val skeletons: SavedSkeletons<InstallationIdHash, Skeleton>

        val authenticator: Authenticator

        fun logged(
            userStorage: UserStorage,
        ): LoggedModel.Dependencies
    }

    @Serializable
    data class Skeleton(
        val userId: MutableStateFlow<UserId?> = MutableStateFlow(null),
    )

    private val skeleton: MutableStateFlow<Skeleton?> = MutableStateFlow(null)

    val state: RootState = RootState(
        phase = skeleton
            .mapWithScope(scope) { scope, skeletonOrNull ->
                skeletonOrNull.foldNullable(
                    ifNull = {
                        RootState.Phase.Unidentified(
                            identify = ::identify,
                        )
                    },
                    ifNotNull = { skeleton ->
                        RootState.Phase.Identified(
                            state = identified(
                                scope = scope,
                                skeleton = skeleton,
                            ),
                        )
                    },
                )
            }
            .toRemoteState(),
    )

    private fun identified(
        scope: CoroutineScope,
        skeleton: Skeleton,
    ): RemoteState<Either<LogoutedState, LoggedState>> = skeleton
        .userId
        .mapState(scope) { userIdOrNull ->
            userIdOrNull?.let(dependencies.usersStorage::findUser)
        }
        .mapWithScope(scope) { scope, userStorageOrNull ->
            userStorageOrNull.foldNullable(
                ifNull = {
                    LogoutedModel(
                        login = ::login,
                    ).state.left()
                },
                ifNotNull = { userStorage ->
                    LoggedModel(
                        scope = scope,
                        dependencies = dependencies.logged(
                            userStorage = userStorage,
                        ),
                        logout = ::logout,
                    ).state.right()
                },
            )
        }
        .toRemoteState()

    private suspend fun identify(
        installationId: InstallationId,
    ) {
        skeleton.value = dependencies.skeletons.acquire(
            key = installationId.hash(),
            connectionScope = scope,
        )
    }

    private suspend fun login(
        credentials: Credentials,
    ): Either<LogoutedState.LoginError, Unit> = skeleton
        .value
        ?.let { currentSkeleton ->
            dependencies
                .authenticator
                .authenticate(credentials)
                ?.let { userId ->
                    currentSkeleton.userId.value = userId
                }
        }
        .foldNullable(
            ifNull = { LogoutedState.LoginError.UnknownCredentials.left() },
            ifNotNull = { Unit.right() },
        )

    private fun logout() {
        skeleton.value?.userId?.value = null
    }
}
