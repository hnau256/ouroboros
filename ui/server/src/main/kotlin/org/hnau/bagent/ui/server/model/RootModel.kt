package org.hnau.bagent.ui.server.model

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.hnau.bagent.db.InstallationIdHash
import org.hnau.bagent.db.InstallationsStorage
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
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.foldNullable
import org.hnau.remotestate.common.RemoteState
import org.hnau.remotestate.common.toRemoteState

class RootModel(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val usersStorage: UsersStorage

        val installationsStorage: InstallationsStorage

        val authenticator: Authenticator

        fun logged(
            userStorage: UserStorage,
        ): LoggedModel.Dependencies
    }

    @Serializable
    data class Skeleton(
        val userId: UserId? = null,
    )

    private class Installation(
        val idHash: InstallationIdHash,
        val skeleton: Skeleton,
    )

    private val installation: MutableStateFlow<Installation?> = MutableStateFlow(null)

    val state: RootState = RootState(
        phase = installation
            .mapState(scope) { installationOrNull -> installationOrNull?.idHash }
            .mapWithScope(scope) { scope, idHashOrNull ->
                idHashOrNull.foldNullable(
                    ifNull = {
                        RootState.Phase.Unidentified(
                            identify = ::identify,
                        )
                    },
                    ifNotNull = {
                        RootState.Phase.Identified(
                            state = identified(scope),
                        )
                    },
                )
            }
            .toRemoteState(),
    )

    private fun identified(
        scope: CoroutineScope,
    ): RemoteState<Either<LogoutedState, LoggedState>> = installation
        .mapState(scope) { installationOrNull ->
            installationOrNull
                ?.skeleton
                ?.userId
                ?.let(dependencies.usersStorage::findUser)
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
        val idHash = installationId.hash()
        val skeleton = dependencies
            .installationsStorage
            .find(idHash)
            ?.let { json -> runCatching { skeletonJson.decodeFromString(Skeleton.serializer(), json) }.getOrNull() }
            ?: Skeleton()
        save(
            Installation(
                idHash = idHash,
                skeleton = skeleton,
            )
        )
    }

    private suspend fun login(
        credentials: Credentials,
    ): Either<LogoutedState.LoginError, Unit> {
        val current = installation.value ?: return LogoutedState.LoginError.UnknownCredentials.left()
        val userId = dependencies
            .authenticator
            .authenticate(credentials)
            ?: return LogoutedState.LoginError.UnknownCredentials.left()
        save(
            Installation(
                idHash = current.idHash,
                skeleton = current.skeleton.copy(userId = userId),
            )
        )
        return Unit.right()
    }

    private suspend fun logout() {
        val current = installation.value ?: return
        save(
            Installation(
                idHash = current.idHash,
                skeleton = current.skeleton.copy(userId = null),
            )
        )
    }

    private suspend fun save(
        newInstallation: Installation,
    ) {
        dependencies.installationsStorage.save(
            idHash = newInstallation.idHash,
            skeleton = skeletonJson.encodeToString(Skeleton.serializer(), newInstallation.skeleton),
        )
        installation.value = newInstallation
    }

    private companion object {

        val skeletonJson: Json = Json {
            ignoreUnknownKeys = true
        }
    }
}
