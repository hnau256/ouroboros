package org.hnau.ouroboros.ui.client.projector.settings.llmconnection.provider.type

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.input.InputProjector
import org.hnau.commons.app.projector.fractal.input.type.toInputProjectorPrototype
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider.type.DeepSeekConfigModel

class DeepSeekConfigProjector(
    scope: CoroutineScope,
    private val model: DeepSeekConfigModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val apiKey: String = "API-ключ",
        val apiKeyShouldNotBeEmpty: String = "Введите API-ключ",
    )

    private val apiKey: InputProjector = model
        .apiKey
        .toInputProjectorPrototype(
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
            ),
        )
        .createInputProjector(
            scope = scope,
            title = dependencies.strings.apiKey,
            startAccessory = {
                SIcon(Drawable.Vector(Icons.Default.Key))
            },
        ) { _, _ ->
            dependencies.strings.apiKeyShouldNotBeEmpty
        }

    @Composable
    internal fun Content() {
        apiKey.Content()
    }
}
