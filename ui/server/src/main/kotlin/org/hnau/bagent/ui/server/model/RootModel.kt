package org.hnau.bagent.ui.server.model

import arrow.core.left
import arrow.core.right
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import org.hnau.bagent.db.SessionsStorage
import org.hnau.bagent.db.UserStorage
import org.hnau.bagent.db.UsersStorage
import org.hnau.bagent.ui.common.RootState
import org.hnau.bagent.ui.common.auth.Credentials
import org.hnau.bagent.ui.server.auth.Authenticator
import org.hnau.bagent.ui.server.auth.hash
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.foldNullable
import org.hnau.remotestate.SessionId
import org.hnau.remotestate.toRemoteState

class RootModel(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
    sessionId: SessionId,
) {

    @Pipe
    interface Dependencies {

        val usersStorage: UsersStorage

        val sessionsStorage: SessionsStorage

        val authenticator: Authenticator

        fun logged(
            userStorage: UserStorage,
        ): LoggedModel.Dependencies
    }

    private val sessionTokenHash = sessionId.hash()

    private val loggedUser: MutableStateFlow<UserStorage?> = dependencies
        .sessionsStorage
        .find(sessionTokenHash)
        ?.let(dependencies.usersStorage::findUser)
        .toMutableStateFlowAsInitial()

    val state: RootState = RootState(
        state = loggedUser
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
            .toRemoteState(),
    )

    private suspend fun login(
        credentials: Credentials,
    ): Boolean {
        val userStorage = dependencies
            .authenticator
            .authenticate(credentials)
            ?.let(dependencies.usersStorage::findUser)
            ?: return false
        dependencies.sessionsStorage.create(
            tokenHash = sessionTokenHash,
            userId = userStorage.userId,
        )
        loggedUser.value = userStorage
        return true
    }

    private suspend fun logout() {
        dependencies.sessionsStorage.delete(
            tokenHash = sessionTokenHash,
        )
        loggedUser.value = null
    }
}
