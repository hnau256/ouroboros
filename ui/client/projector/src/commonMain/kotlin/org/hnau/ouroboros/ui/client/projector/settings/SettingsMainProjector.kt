package org.hnau.ouroboros.ui.client.projector.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Key
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.projector.fractal.SButton
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.SItem
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.context.FContext
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.fractal.table.lazy.cells
import org.hnau.commons.app.projector.fractal.table.lazy.separator
import org.hnau.commons.app.projector.fractal.utils.Mood
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.instant
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.ouroboros.ui.client.model.settings.SettingsMainModel
import org.hnau.ouroboros.ui.client.model.settings.fold
import org.hnau.ouroboros.ui.client.projector.settings.llmconnection.LLMConnectionProjector
import org.hnau.ouroboros.ui.client.projector.settings.maincircle.MainCircleUserPromptProjector

class SettingsMainProjector(
    private val model: SettingsMainModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings

        fun llmConnectionConfig(
            strings: LLMConnectionProjector.Tab.Strings,
        ): LLMConnectionProjector.Tab.Dependencies

        fun mainCircleUserPrompt(
            strings: MainCircleUserPromptProjector.Tab.Strings,
        ): MainCircleUserPromptProjector.Tab.Dependencies
    }

    data class Strings(
        val settings: String = "Настройки",
        val logout: String = "Выйти",
        val llmConnectionConfig: String = "Подключение к LLM",
        val mainCircleUserPrompt: String = "Промпт главного цикла",
        val llmConnectionTab: LLMConnectionProjector.Tab.Strings = LLMConnectionProjector.Tab.Strings(),
        val mainCircleUserPromptTab: MainCircleUserPromptProjector.Tab.Strings =
            MainCircleUserPromptProjector.Tab.Strings(),
    )

    @SealUp(
        variants = [
            Variant(type = LLMConnectionProjector.Tab::class),
            Variant(type = MainCircleUserPromptProjector.Tab::class),
        ],
    )
    interface Tab {

        val isSuccess: StateFlow<Boolean>

        @Composable
        fun Content()

        companion object
    }

    private data class TabInfo(
        val title: String,
        val projector: SettingsMainProjectorTab,
        val open: () -> Unit,
    )

    private val tabs: List<TabInfo> = model
        .tabs
        .map { (val tab = first, val open = second) ->
            (val title = first, val projector = second) = tab.fold(
                ifLlmConnectionModelTab = { llmConnectionConfigModel ->
                    val projector = Tab.llmConnectionProjectorTab(
                        model = llmConnectionConfigModel,
                        dependencies = dependencies.llmConnectionConfig(
                            strings = dependencies.strings.llmConnectionTab,
                        ),
                    )
                    val title = dependencies
                        .strings
                        .llmConnectionConfig
                    title to projector
                },
                ifMainCircleUserPromptModelTab = { mainCircleUserPromptModel ->
                    val projector = Tab.mainCircleUserPromptProjectorTab(
                        model = mainCircleUserPromptModel,
                        dependencies = dependencies.mainCircleUserPrompt(
                            strings = dependencies.strings.mainCircleUserPromptTab,
                        ),
                    )
                    val title = dependencies
                        .strings
                        .mainCircleUserPrompt
                    title to projector
                },
            )
            TabInfo(
                title = title,
                projector = projector,
                open = open,
            )
        }

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        SScreen(
            contentPadding = contentPadding,
            title = { SText(dependencies.strings.settings) },
        ) {
            SLazyTable(
                orientation = Orientation.Vertical,
            ) {
                cells(
                    items = tabs,
                    key = { (val projector) -> projector.ordinal },
                ) { (val title, val projector, val open) ->
                    val success by projector.isSuccess.collectAsState()
                    FContext(
                        update = {
                            copy(
                                mood = success.foldBoolean(
                                    ifTrue = { Mood.default },
                                    ifFalse = { Mood.Error },
                                )
                            )
                        }
                    ) {
                        SPanel(
                            actionOrElseOrDisabled = ActionOrElse.instant(open),
                            contentOrientation = Orientation.Horizontal,
                        ) {
                            SItem(
                                startAccessory = {
                                    SIcon(
                                        Drawable.Painter(
                                            rememberVectorPainter(
                                                projector.fold(
                                                    ifLlmConnectionProjectorTab = { Icons.Default.Key },
                                                    ifMainCircleUserPromptProjectorTab = { Icons.AutoMirrored.Filled.Rule },
                                                )
                                            )
                                        )
                                    )
                                },
                                topAccessory = {
                                    SText(
                                        text = title,
                                    )
                                },
                                endAccessory = {
                                    SIcon(
                                        Drawable.Painter(
                                            rememberVectorPainter(
                                                image = Icons.Default.ChevronRight,
                                            )
                                        )
                                    )
                                },
                            ) {
                                projector.Content()
                            }
                        }
                    }
                }
                separator(key = "tabs_logout_separator")
                cell(key = "logout") {
                    SButton(
                        modifier = Modifier.fillMaxWidth(),
                        actionOrElseOrDisabled = model.logout.collectAsState().value,
                        titleOrIcon = TitleOrIcon.Both(
                            title = dependencies.strings.logout,
                            icon = Drawable.Painter(
                                rememberVectorPainter(
                                    Icons.AutoMirrored.Filled.Logout,
                                )
                            )
                        ),
                    )
                }
            }
        }
    }
}
