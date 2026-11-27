package org.hnau.bagent.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.CancellationException
import org.hnau.bagent.ui.common.LogoutedState
import org.hnau.bagent.ui.common.auth.Credentials
import org.hnau.bagent.ui.common.auth.Login
import org.hnau.bagent.ui.common.auth.Password
import org.hnau.commons.app.projector.fractal.SButton
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.STextField
import org.hnau.commons.app.projector.fractal.context.FContext
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.fractal.utils.Mood
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.gen.pipe.annotations.Pipe

class LogoutedProjector(
    private val state: LogoutedState,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val localization: Localization
    }

    private enum class Error {
        UnknownCredentials,
        ConnectionError,
    }

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        val localization = dependencies.localization
        var login by rememberSaveable { mutableStateOf("") }
        var password by rememberSaveable { mutableStateOf("") }
        var error by remember { mutableStateOf<Error?>(null) }
        val credentials = remember(login, password) { credentialsOrNull(login, password) }
        val signIn = rememberActionOrInProgress {
            val currentCredentials = credentials ?: return@rememberActionOrInProgress
            error = null
            error = try {
                Error.UnknownCredentials.takeUnless { state.login(currentCredentials) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                Error.ConnectionError
            }
        }
        SScreen(
            contentPadding = contentPadding,
            title = { SText(localization.signInTitle) },
        ) {
            SLazyTable(
                orientation = Orientation.Vertical,
            ) {
                cell(key = "login") {
                    SPanel(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        SText(localization.login)
                        STextField(
                            modifier = Modifier.fillMaxWidth(),
                            value = login,
                            onValueChanged = { newLogin ->
                                login = newLogin
                                error = null
                            },
                        )
                    }
                }
                cell(key = "password") {
                    SPanel(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        SText(localization.password)
                        STextField(
                            modifier = Modifier.fillMaxWidth(),
                            value = password,
                            onValueChanged = { newPassword ->
                                password = newPassword
                                error = null
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            outputTransformation = passwordMask,
                        )
                    }
                }
                val currentError = error
                if (currentError != null) {
                    cell(key = "error") {
                        FContext(
                            update = { copy(mood = Mood.Error) },
                        ) {
                            SPanel(
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                SText(
                                    when (currentError) {
                                        Error.UnknownCredentials -> localization.unknownCredentials
                                        Error.ConnectionError -> localization.connectionError
                                    }
                                )
                            }
                        }
                    }
                }
                cell(key = "sign_in") {
                    SButton(
                        modifier = Modifier.fillMaxWidth(),
                        actionOrElseOrDisabled = signIn.takeIf { credentials != null },
                        titleOrIcon = TitleOrIcon.Title(localization.signIn),
                    )
                }
            }
        }
    }

    private companion object {

        fun credentialsOrNull(
            login: String,
            password: String,
        ): Credentials? = Login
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

        val passwordMask: OutputTransformation = OutputTransformation {
            replace(0, length, "•".repeat(length))
        }
    }
}
