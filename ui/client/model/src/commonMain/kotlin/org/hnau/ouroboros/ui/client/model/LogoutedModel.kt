package org.hnau.ouroboros.ui.client.model

import arrow.core.None
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.app.model.input.InputModel
import org.hnau.commons.app.model.input.InputSkeleton
import org.hnau.commons.app.model.input.InputType
import org.hnau.commons.app.model.input.factory.InputModelFactory
import org.hnau.commons.app.model.input.factory.createModel
import org.hnau.commons.app.model.input.factory.toInputModelFactory
import org.hnau.commons.app.model.input.parser.ParsingMapper
import org.hnau.commons.app.model.messages.SharedMessagesHolder
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.flow.state.combineState
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.coroutines.fold
import org.hnau.commons.kotlin.coroutines.map
import org.hnau.commons.kotlin.coroutines.operationOrInProgressIfExecuting
import org.hnau.ouroboros.ui.common.LogoutedState
import org.hnau.ouroboros.ui.common.auth.Credentials
import org.hnau.ouroboros.ui.common.auth.Login
import org.hnau.ouroboros.ui.common.auth.Password
import org.hnau.remotestate.client.invokeCatching

class LogoutedModel(
    scope: CoroutineScope,
    skeleton: Skeleton,
    dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val state: LogoutedState

        val networkErrorShower: NetworkErrorShower
    }

    @Serializable
    data class Skeleton(
        val login: InputSkeleton<String, Login> = InputSkeleton(
            initialValue = None,
            state = "".toMutableStateFlowAsInitial(),
        ),
        val password: InputSkeleton<String, Password> = InputSkeleton(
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
            skeleton = skeleton.password,
        )

    @Fold
    sealed interface Message {

        data class LoginFailed(
            val error: LogoutedState.LoginError,
        ) : Message
    }

    private val messagesHolder: SharedMessagesHolder<Message> = SharedMessagesHolder()

    val messages: Flow<Message>
        get() = messagesHolder.messages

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
            dependencies
                .state
                .login
                .invokeCatching(credentials)
                .fold(
                    ifLeft = dependencies.networkErrorShower::show,
                    ifRight = { result ->
                        result
                            .leftOrNull()
                            ?.let(Message::LoginFailed)
                            ?.let(messagesHolder::sendMessage)
                    },
                )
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

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler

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
