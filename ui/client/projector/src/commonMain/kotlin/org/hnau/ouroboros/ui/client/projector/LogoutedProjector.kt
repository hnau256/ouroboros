package org.hnau.ouroboros.ui.client.projector

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.map
import org.hnau.commons.app.projector.fractal.SButton
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.context.LocalFContext
import org.hnau.commons.app.projector.fractal.context.color
import org.hnau.commons.app.projector.fractal.distance.LocalDistance
import org.hnau.commons.app.projector.fractal.input.InputProjector
import org.hnau.commons.app.projector.fractal.input.type.toInputProjectorPrototype
import org.hnau.commons.app.projector.fractal.padding.LocalContentPadding
import org.hnau.commons.app.projector.fractal.size.units
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.uikit.bubble.Bubble
import org.hnau.commons.app.projector.uikit.bubble.BubblesShower
import org.hnau.commons.app.projector.uikit.bubble.showBubbles
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.app.projector.utils.plus
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.ui.client.model.LogoutedModel
import org.hnau.ouroboros.ui.client.model.fold
import org.hnau.ouroboros.ui.common.auth.fold
import org.hnau.ouroboros.ui.common.fold

class LogoutedProjector(
    scope: CoroutineScope,
    private val model: LogoutedModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings

        val bubblesShower: BubblesShower
    }

    data class Strings(
        val login: String = "Логин",
        val password: String = "Пароль",
        val loginShouldNotBeEmpty: String = "Введите логин",
        val passwordShouldNotBeEmpty: String = "Введите пароль",
        val signIn: String = "Войти",
        val unknownCredentials: String = "Неверный логин или пароль",
    )

    init {
        dependencies.bubblesShower.showBubbles(
            scope = scope,
            bubbles = model
                .messages
                .map { message ->
                    message
                        .fold(
                            ifLoginFailed = { loginError ->
                                loginError.fold(
                                    ifUnknownCredentials = { dependencies.strings.unknownCredentials },
                                )
                            },
                        )
                        .let(::Bubble)
                },
        )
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
            title = dependencies.strings.login,
            startAccessory = { SIcon(Drawable.Vector(Icons.Default.Person)) },
        ) { _, error ->
            error.fold(
                ifEmpty = { dependencies.strings.loginShouldNotBeEmpty },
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
            title = dependencies.strings.password,
            startAccessory = { SIcon(Drawable.Vector(Icons.Default.Password)) },
        ) { _, error ->
            error.fold(
                ifEmpty = { dependencies.strings.passwordShouldNotBeEmpty },
            )
        }

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        val strings = dependencies.strings
        CompositionLocalProvider(
            LocalContentPadding provides contentPadding + LocalDistance.current.units.paddingValues.vertical.medium,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LocalFContext.current.color),
                contentAlignment = Alignment.Center,
            ) {
                SLazyTable(
                    orientation = Orientation.Vertical,
                    modifier = Modifier.widthIn(max = 400.dp),
                ) {
                    cell(key = "login") { login.Content() }
                    cell(key = "password") { password.Content() }
                    cell(key = "sign_in") {
                        SButton(
                            actionOrElseOrDisabled = model.signIn.collectAsState().value,
                            titleOrIcon = TitleOrIcon.Both(
                                title = strings.signIn,
                                icon = Drawable.Vector(Icons.AutoMirrored.Filled.Login),
                            ),
                        )
                    }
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
