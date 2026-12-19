package org.hnau.ouroboros.ui.client.projector.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Key
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import org.hnau.ouroboros.ui.client.model.settings.SettingsMainModel
import org.hnau.ouroboros.ui.client.model.settings.fold
import org.hnau.ouroboros.ui.client.projector.Localization
import org.hnau.ouroboros.ui.client.projector.settings.llmconnection.LLMConnectionConfigProjector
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
import org.hnau.commons.app.projector.uikit.bubble.Bubble
import org.hnau.commons.app.projector.uikit.bubble.BubblesShower
import org.hnau.commons.app.projector.uikit.bubble.showBubbles
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.instant
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.mapFirst

class SettingsMainProjector(
    scope: CoroutineScope,
    private val model: SettingsMainModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val localization: Localization

        val bubblesShower: BubblesShower

        fun llmConnectionConfig(): LLMConnectionConfigProjector.Tab.Dependencies
    }

    @SealUp(
        variants = [
            Variant(
                type = LLMConnectionConfigProjector.Tab::class,
                identifier = "llmConnectionConfig",
            ),
        ],
        sealedInterfaceName = "SettingMainTab",
        wrappedValuePropertyName = "tab",
    )
    interface Tab {

        val isSuccess: StateFlow<Boolean>

        @Composable
        fun Content()

        companion object
    }

    private data class TabInfo(
        val title: String,
        val projector: SettingMainTab,
        val open: () -> Unit,
    )

    private val tabs: List<TabInfo> = model
        .tabs
        .map { (val tab = first, val open = second) ->
            (val title = first, val projector = second) = tab.fold(
                ifLlmConnectionConfig = { lLMConnectionConfigModel ->
                    val projector = Tab.llmConnectionConfig(
                        model = lLMConnectionConfigModel,
                        dependencies = dependencies.llmConnectionConfig(),
                    )
                    val title = dependencies
                        .localization
                        .llmConnectionConfig
                    title to projector
                }
            )
            TabInfo(
                title = title,
                projector = projector,
                open = open,
            )
        }

    init {
        dependencies.bubblesShower.showBubbles(
            scope = scope,
            bubbles = model
                .messages
                .map { message ->
                    message
                        .fold(
                            ifCallFailed = { dependencies.localization.connectionError },
                        )
                        .let(::Bubble)
                },
        )
    }

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        SScreen(
            contentPadding = contentPadding,
            title = { SText(dependencies.localization.settings) },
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
                            importanceToActivate = null,
                        ) {
                            SItem(
                                startAccessory = {
                                    SIcon(
                                        Drawable.Painter(
                                            rememberVectorPainter(
                                                projector.fold(
                                                    ifLlmConnectionConfig = { Icons.Default.Key },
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
                            title = dependencies.localization.logout,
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
