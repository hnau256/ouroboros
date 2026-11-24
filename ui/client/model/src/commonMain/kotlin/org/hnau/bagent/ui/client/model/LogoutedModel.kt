package org.hnau.bagent.ui.client.model

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.bagent.ui.common.LogoutedState
import org.hnau.bagent.ui.common.auth.Credentials
import org.hnau.bagent.ui.common.auth.Login
import org.hnau.bagent.ui.common.auth.Password
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrInProgressIfExecuting
import org.hnau.commons.kotlin.coroutines.flow.state.combineState
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.foldNullable

class LogoutedModel(
    scope: CoroutineScope,
    private val state: LogoutedState,
    private val skeleton: Skeleton,
) {

    @Serializable
    data class Skeleton(
        var login: String = "",
    )

    enum class Error {
        UnknownCredentials,
        ConnectionError,
    }

    private val mutableLogin: MutableStateFlow<String> = skeleton.login.toMutableStateFlowAsInitial()

    val login: StateFlow<String>
        get() = mutableLogin

    private val mutablePassword: MutableStateFlow<String> = "".toMutableStateFlowAsInitial()

    val password: StateFlow<String>
        get() = mutablePassword

    private val mutableError: MutableStateFlow<Error?> = null.toMutableStateFlowAsInitial()

    val error: StateFlow<Error?>
        get() = mutableError

    fun onLoginChanged(
        newLogin: String,
    ) {
        skeleton.login = newLogin
        mutableLogin.value = newLogin
        mutableError.value = null
    }

    fun onPasswordChanged(
        newPassword: String,
    ) {
        mutablePassword.value = newPassword
        mutableError.value = null
    }

    private val credentials: StateFlow<Credentials?> = combineState(
        scope = scope,
        first = login,
        second = password,
    ) { login, password ->
        Login
            .createOrError(login)
            .getOrNull()
            ?.let { validLogin ->
                Password
                    .createOrError(password)
                    .getOrNull()
                    ?.let { validPassword ->
                        Credentials(
                            login = validLogin,
                            password = validPassword,
                        )
                    }
            }
    }

    val signIn: StateFlow<ActionOrElse<Unit, CancelOrInProgress.InProgress>?> = credentials
        .flatMapWithScope(scope) { scope, credentialsOrNull ->
            credentialsOrNull.foldNullable(
                ifNull = { null.toMutableStateFlowAsInitial() },
                ifNotNull = { credentials ->
                    actionOrInProgressIfExecuting(scope) {
                        signIn(credentials)
                    }
                },
            )
        }

    private suspend fun signIn(
        credentials: Credentials,
    ) {
        mutableError.value = null
        val success = try {
            state.login(credentials)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            mutableError.value = Error.ConnectionError
            return
        }
        if (!success) {
            mutableError.value = Error.UnknownCredentials
        }
    }
}
