package org.hnau.bagent.ui.server.presenter

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import org.hnau.bagent.db.InstallationIdHash
import org.hnau.bagent.db.SessionsStorage
import org.hnau.bagent.processor.UserProcessor
import org.hnau.bagent.processor.UsersProcessor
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

class RootPresenter(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val usersProcessor: UsersProcessor

        val sessionsStorage: SessionsStorage

        val authenticator: Authenticator

        fun logged(
            userProcessor: UserProcessor,
        ): LoggedPresenter.Dependencies
    }

    private val idHash: MutableStateFlow<InstallationIdHash?> = MutableStateFlow(null)

    val state: RootState = RootState(
        phase = idHash
            .mapWithScope(scope) { scope, idHashOrNull ->
                idHashOrNull.foldNullable(
                    ifNull = {
                        RootState.Phase.Unidentified(
                            identify = ::identify,
                        )
                    },
                    ifNotNull = { idHash ->
                        RootState.Phase.Identified(
                            state = identified(
                                scope = scope,
                                idHash = idHash,
                            ),
                        )
                    },
                )
            }
            .toRemoteState(),
    )

    private fun identified(
        scope: CoroutineScope,
        idHash: InstallationIdHash,
    ): RemoteState<Either<LogoutedState, LoggedState>> = dependencies
        .sessionsStorage
        .sessions
        .mapState(scope) { sessions -> sessions[idHash] }
        .mapState(scope) { userIdOrNull ->
            userIdOrNull?.let(dependencies.usersProcessor::findUser)
        }
        .mapWithScope(scope) { scope, userProcessorOrNull ->
            userProcessorOrNull.foldNullable(
                ifNull = {
                    LogoutedPresenter(
                        login = { credentials ->
                            login(
                                idHash = idHash,
                                credentials = credentials,
                            )
                        },
                    ).state.left()
                },
                ifNotNull = { userProcessor ->
                    LoggedPresenter(
                        scope = scope,
                        dependencies = dependencies.logged(
                            userProcessor = userProcessor,
                        ),
                        logout = { dependencies.sessionsStorage.remove(idHash) },
                    ).state.right()
                },
            )
        }
        .toRemoteState()

    private suspend fun identify(
        installationId: InstallationId,
    ) {
        val newIdHash = installationId.hash()
        dependencies.sessionsStorage.touch(newIdHash)
        idHash.value = newIdHash
    }

    private suspend fun login(
        idHash: InstallationIdHash,
        credentials: Credentials,
    ): Either<LogoutedState.LoginError, Unit> = dependencies
        .authenticator
        .authenticate(credentials)
        .foldNullable(
            ifNull = { LogoutedState.LoginError.UnknownCredentials.left() },
            ifNotNull = { userId ->
                dependencies.sessionsStorage.save(
                    idHash = idHash,
                    userId = userId,
                )
                Unit.right()
            },
        )
}
