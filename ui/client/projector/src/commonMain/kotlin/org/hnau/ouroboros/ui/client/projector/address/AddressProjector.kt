package org.hnau.ouroboros.ui.client.projector.address

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.SwapHoriz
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
import org.hnau.commons.app.projector.fractal.SButton
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.context.LocalFContext
import org.hnau.commons.app.projector.fractal.context.color
import org.hnau.commons.app.projector.fractal.distance.LocalDistance
import org.hnau.commons.app.projector.fractal.input.InputProjector
import org.hnau.commons.app.projector.fractal.input.createInputProjector
import org.hnau.commons.app.projector.fractal.input.type.toInputProjectorPrototype
import org.hnau.commons.app.projector.fractal.padding.LocalContentPadding
import org.hnau.commons.app.projector.fractal.size.units
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.app.projector.utils.plus
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.ui.client.model.address.AddressModel
import org.hnau.ouroboros.ui.client.model.server.fold
import org.hnau.ouroboros.ui.client.model.server.scheme

class AddressProjector(
    scope: CoroutineScope,
    private val model: AddressModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val protocol: String = "Протокол",
        val serverAddress: String = "Адрес",
        val serverAddressShouldNotBeEmpty: String = "Введите адрес",
        val serverAddressIncorrect: String = "Некорректный адрес",
        val port: String = "Порт",
        val portShouldNotBeEmpty: String = "Введите порт",
        val portIncorrect: String = "Некорректный порт",
        val connect: String = "Подключиться",
    )

    private val protocol: InputProjector = model
        .protocol
        .toInputProjectorPrototype { protocol ->
            SText(protocol.scheme)
        }
        .createInputProjector(
            scope = scope,
            title = dependencies.strings.protocol,
            startAccessory = {
                SIcon(Drawable.Vector(Icons.Default.SwapHoriz))
            },
        )

    private val host: InputProjector = model
        .host
        .toInputProjectorPrototype(
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Next,
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
            ),
            requestFocusOnStart = true,
        )
        .createInputProjector(
            scope = scope,
            title = dependencies.strings.serverAddress,
            startAccessory = {
                SIcon(Drawable.Vector(Icons.Default.Dns))
            },
        ) { _, error ->
            error.fold(
                ifEmpty = { dependencies.strings.serverAddressShouldNotBeEmpty },
                ifInvalid = { dependencies.strings.serverAddressIncorrect },
            )
        }

    private val port: InputProjector = model
        .port
        .toInputProjectorPrototype(
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
            ),
            onKeyboardAction = { model.saveIfAvailable() },
            showClearButton = false,
        )
        .createInputProjector(
            scope = scope,
            title = dependencies.strings.port,
            startAccessory = {
                SIcon(Drawable.Vector(Icons.Default.Numbers))
            },
        ) { _, error ->
            error.fold(
                ifEmpty = { dependencies.strings.portShouldNotBeEmpty },
                ifInvalid = { dependencies.strings.portIncorrect },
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
                    cell(key = "protocol") { protocol.Content() }
                    cell(key = "host") { host.Content() }
                    cell(key = "port") { port.Content() }
                    cell(key = "save") {
                        SButton(
                            actionOrElseOrDisabled = model.save.collectAsState().value,
                            titleOrIcon = TitleOrIcon.Both(
                                title = strings.connect,
                                icon = Drawable.Vector(Icons.AutoMirrored.Filled.Login),
                            ),
                        )
                    }
                }
            }
        }
    }
}
