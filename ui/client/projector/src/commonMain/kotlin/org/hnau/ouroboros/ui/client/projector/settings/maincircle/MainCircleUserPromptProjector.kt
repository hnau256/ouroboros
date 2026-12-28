package org.hnau.ouroboros.ui.client.projector.settings.maincircle

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.filled.Save
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.projector.fractal.SButton
import org.hnau.commons.app.projector.fractal.SContentWithActions
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.SItem
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.STextField
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.app.projector.utils.collectAsMutableAccessor
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.ouroboros.ui.client.model.settings.maincircle.MainCircleUserPromptModel

class MainCircleUserPromptProjector(
    private val model: MainCircleUserPromptModel,
    private val dependencies: Dependencies,
) {

    class Tab(
        private val model: MainCircleUserPromptModel.Tab,
        private val dependencies: Dependencies,
    ) {

        @Pipe
        interface Dependencies {

            val strings: Strings
        }

        data class Strings(
            val notConfigured: String = "Не настроено",
        )

        val isSuccess: StateFlow<Boolean> =
            true.toMutableStateFlowAsInitial()

        @Composable
        internal fun Content() {
            SText(
                text = model
                    .prompt
                    .collectAsState()
                    .value
                    ?.markDown
                    ?.text
                    ?: dependencies.strings.notConfigured,
            )
        }
    }

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val mainCircleUserPrompt: String = "Промпт главного цикла",
        val save: String = "Сохранить",
    )

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        val strings = dependencies.strings
        SScreen(
            contentPadding = contentPadding,
            title = { SText(strings.mainCircleUserPrompt) },
        ) {
            SContentWithActions(
                content = {
                    SLazyTable(
                        orientation = Orientation.Vertical,
                    ) {
                        cell(key = "main_circle_user_prompt") {
                            SPanel(
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                SItem(
                                    startAccessory = {
                                        SIcon(Drawable.Vector(Icons.AutoMirrored.Filled.Rule))
                                    },
                                    topAccessory = {
                                        SText(strings.mainCircleUserPrompt)
                                    },
                                ) {
                                    var input: String by model
                                        .input
                                        .collectAsMutableAccessor()
                                    STextField(
                                        value = input,
                                        onValueChanged = { input = it },
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Sentences,
                                            autoCorrectEnabled = true,
                                            keyboardType = KeyboardType.Text,
                                            imeAction = ImeAction.Default,
                                        ),
                                        lineLimits = TextFieldLineLimits.MultiLine(
                                            minHeightInLines = 3,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                },
                actions = {
                    SButton(
                        modifier = Modifier.fillMaxWidth(),
                        actionOrElseOrDisabled = model
                            .save
                            .collectAsState()
                            .value,
                        titleOrIcon = TitleOrIcon.Both(
                            title = strings.save,
                            icon = Drawable.Vector(Icons.Default.Save),
                        ),
                    )
                },
            )
        }
    }
}
