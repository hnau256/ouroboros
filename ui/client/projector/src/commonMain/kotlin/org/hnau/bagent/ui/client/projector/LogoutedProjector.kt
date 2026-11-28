package org.hnau.bagent.ui.client.projector

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import org.hnau.bagent.ui.client.model.LogoutedModel
import org.hnau.bagent.ui.common.auth.fold
import org.hnau.bagent.ui.common.fold
import org.hnau.commons.app.projector.fractal.SButton
import org.hnau.commons.app.projector.fractal.SContentWithActions
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.input.InputProjector
import org.hnau.commons.app.projector.fractal.input.type.toInputProjectorPrototype
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.uikit.bubble.BubblesShower
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.remotestate.utils.ui.toBubble

class LogoutedProjector(
    scope: CoroutineScope,
    private val model: LogoutedModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val localization: Localization

        val bubblesShower: BubblesShower
    }

    init {
        model
            .errors
            .onEach { error ->
                dependencies.bubblesShower.showBubble(
                    error.toBubble(callErrorMessage = dependencies.localization.connectionError) { loginError ->
                        loginError.fold(
                            ifUnknownCredentials = { dependencies.localization.unknownCredentials },
                        )
                    },
                )
            }
            .launchIn(scope)
    }

    private val login: InputProjector = model
        .login
        .toInputProjectorPrototype(
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next,
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
            ),
            requestFocusOnStart = true,
        )
        .createInputProjector(
            scope = scope,
            title = dependencies.localization.login,
            startAccessory = { SIcon(Drawable.Vector(Icons.Default.Person)) },
        ) { _, error ->
            error.fold(
                ifEmpty = { dependencies.localization.loginShouldNotBeEmpty },
            )
        }

    private val password: InputProjector = model
        .password
        .toInputProjectorPrototype(
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
            ),
            onKeyboardAction = { model.signInIfAvailable() },
            showClearButton = false,
            outputTransformation = passwordMask,
        )
        .createInputProjector(
            scope = scope,
            title = dependencies.localization.password,
            startAccessory = { SIcon(Drawable.Vector(Icons.Default.Password)) },
        ) { _, error ->
            error.fold(
                ifEmpty = { dependencies.localization.passwordShouldNotBeEmpty },
            )
        }

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        val localization = dependencies.localization
        SScreen(
            contentPadding = contentPadding,
            title = { SText(localization.signInTitle) },
        ) {
            Box(
                contentAlignment = Alignment.Center,
            ) {
                SContentWithActions(
                    modifier = Modifier.widthIn(
                        max = 480.dp,
                    ),
                    content = {
                        SLazyTable(
                            orientation = Orientation.Vertical,
                        ) {
                            cell(key = "login") { login.Content() }
                            cell(key = "password") { password.Content() }
                        }
                    },
                    actions = {
                        SButton(
                            actionOrElseOrDisabled = model.signIn.collectAsState().value,
                            titleOrIcon = TitleOrIcon.Both(
                                title = localization.signIn,
                                icon = Drawable.Vector(Icons.AutoMirrored.Filled.Login),
                            ),
                        )
                    },
                )
            }
        }
    }

    private companion object {

        val passwordMask: OutputTransformation = OutputTransformation {
            replace(0, length, "•".repeat(length))
        }
    }
}
