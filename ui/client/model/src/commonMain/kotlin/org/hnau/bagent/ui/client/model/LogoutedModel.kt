package org.hnau.bagent.ui.client.model

import arrow.core.None
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.serialization.Serializable
import org.hnau.bagent.ui.client.model.utils.RemoteCallError
import org.hnau.bagent.ui.client.model.utils.toRemoteCallResult
import org.hnau.bagent.ui.common.LogoutedState
import org.hnau.bagent.ui.common.auth.Credentials
import org.hnau.bagent.ui.common.auth.Login
import org.hnau.bagent.ui.common.auth.Password
import org.hnau.commons.app.model.input.InputModel
import org.hnau.commons.app.model.input.InputSkeleton
import org.hnau.commons.app.model.input.InputType
import org.hnau.commons.app.model.input.factory.InputModelFactory
import org.hnau.commons.app.model.input.factory.createModel
import org.hnau.commons.app.model.input.factory.toInputModelFactory
import org.hnau.commons.app.model.input.parser.ParsingMapper
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.flow.state.combineState
import org.hnau.commons.kotlin.coroutines.fold
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.coroutines.map
import org.hnau.commons.kotlin.coroutines.operationOrInProgressIfExecuting
import org.hnau.commons.kotlin.it
import org.hnau.remotestate.client.invokeCatching

class LogoutedModel(
    scope: CoroutineScope,
    private val state: LogoutedState,
    skeleton: Skeleton,
) {

    @Serializable
    data class Skeleton(
        val login: InputSkeleton<String, Login> = InputSkeleton(
            initialValue = None,
            state = "".toMutableStateFlowAsInitial(),
        ),
    )

    val login: InputModel<String, Login, Login.ValidationError, InputType.Edit> =
        loginInputFactory.createModel(
            scope = scope,
            skeleton = skeleton.login,
        )

    val password: InputModel<String, Password, Password.ValidationError, InputType.Edit> =
        passwordInputFactory.createModel(
            scope = scope,
            skeleton = InputSkeleton(
                initialValue = None,
                state = "".toMutableStateFlowAsInitial(),
            ),
        )

    private val errorsChannel: Channel<RemoteCallError<LogoutedState.LoginError>> = Channel(Channel.UNLIMITED)

    val errors: Flow<RemoteCallError<LogoutedState.LoginError>> = errorsChannel.receiveAsFlow()

    private val credentials: StateFlow<Credentials?> = combineState(
        scope = scope,
        first = login.valueOrError,
        second = password.valueOrError,
    ) { loginOrError, passwordOrError ->
        loginOrError.getOrNull()?.let { validLogin ->
            passwordOrError.getOrNull()?.let { validPassword ->
                Credentials(
                    login = validLogin,
                    password = validPassword,
                )
            }
        }
    }

    private val signInOperation: StateFlow<ActionOrElse<Credentials, CancelOrInProgress.InProgress>> =
        operationOrInProgressIfExecuting(scope) { _, credentials ->
            state
                .login
                .invokeCatching(credentials)
                .toRemoteCallResult(::it)
                .onLeft(errorsChannel::trySend)
        }

    val signIn: StateFlow<ActionOrElse<Unit, CancelOrInProgress.InProgress>?> = combineState(
        scope = scope,
        first = credentials,
        second = signInOperation,
    ) { credentialsOrNull, signInOrElse ->
        credentialsOrNull?.let { validCredentials ->
            signInOrElse.map { _: Unit -> validCredentials }
        }
    }

    fun signInIfAvailable() {
        signIn.value?.fold(
            ifAction = { signIn -> signIn(Unit) },
            ifElse = {},
        )
    }

    companion object {

        private val loginInputFactory: InputModelFactory<String, Login, Login.ValidationError, InputType.Edit> =
            InputType.Edit.toInputModelFactory(
                ParsingMapper(
                    encode = Login::login,
                    parse = Login.Companion::createOrError,
                ),
            )

        private val passwordInputFactory: InputModelFactory<String, Password, Password.ValidationError, InputType.Edit> =
            InputType.Edit.toInputModelFactory(
                ParsingMapper(
                    encode = Password::login,
                    parse = Password.Companion::createOrError,
                ),
            )
    }
}
