package org.hnau.bagent.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.CoroutineScope
import org.hnau.bagent.ui.client.model.LogoutedModel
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
    scope: CoroutineScope,
    private val model: LogoutedModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val localization: Localization
    }

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        val localization = dependencies.localization
        val error = model.error.collectAsState().value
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
                            value = model.login.collectAsState().value,
                            onValueChanged = model::onLoginChanged,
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
                            value = model.password.collectAsState().value,
                            onValueChanged = model::onPasswordChanged,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            outputTransformation = passwordMask,
                        )
                    }
                }
                if (error != null) {
                    cell(key = "error") {
                        FContext(
                            update = { copy(mood = Mood.Error) },
                        ) {
                            SPanel(
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                SText(
                                    when (error) {
                                        LogoutedModel.Error.UnknownCredentials -> localization.unknownCredentials
                                        LogoutedModel.Error.ConnectionError -> localization.connectionError
                                    }
                                )
                            }
                        }
                    }
                }
                cell(key = "sign_in") {
                    SButton(
                        modifier = Modifier.fillMaxWidth(),
                        actionOrElseOrDisabled = model.signIn.collectAsState().value,
                        titleOrIcon = TitleOrIcon.Title(localization.signIn),
                    )
                }
            }
        }
    }

    private companion object {

        val passwordMask: OutputTransformation = OutputTransformation {
            replace(0, length, "•".repeat(length))
        }
    }
}
