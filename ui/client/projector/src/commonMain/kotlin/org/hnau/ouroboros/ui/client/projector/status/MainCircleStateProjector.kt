package org.hnau.ouroboros.ui.client.projector.status

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.projector.fractal.SButton
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.SItem
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.context.FContext
import org.hnau.commons.app.projector.fractal.padding.LocalContentPaddingBox
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTableScope
import org.hnau.commons.app.projector.fractal.table.lazy.Subtable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.fractal.utils.Mood
import org.hnau.commons.app.projector.uikit.line.weight
import org.hnau.commons.app.projector.uikit.state.StateContent
import org.hnau.commons.app.projector.uikit.transition.TransitionSpec
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.ui.client.model.status.MainCircleStateModel
import org.hnau.ouroboros.ui.client.model.status.fold
import org.hnau.ouroboros.ui.client.model.status.ordinal

class MainCircleStateProjector(
    private val scope: CoroutineScope,
    private val dependencies: Dependencies,
    private val model: MainCircleStateModel,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val mainCircleState: String = "Статус главного цикла",
        val mainCircleStateIterationError: (error: String) -> String = { error ->
            "Ошибка итерации: $error"
        },
        val mainCircleStateWorking: String = "Работает",
        val mainCircleStateWaitingForLLMConfig: String = "Ожидание настройки подключения к поставщику LLM",
        val mainCircleStateWaitingForNewMemoryRecords: String = "Ожидание новых событий",
    )

    private data class StateUIInfo(
        val icon: ImageVector?,
        val title: String,
        val mood: Mood,
        val contextAction: ContextAction? = null,
    ) {

        data class ContextAction(
            val icon: ImageVector,
            val actionOrInProgress: StateFlow<ActionOrElse<Unit, CancelOrInProgress>>,
        )
    }

    private val stateUiInfo: StateFlow<IndexedValue<StateUIInfo>> = model
        .state
        .mapState(scope) { state ->
            IndexedValue(
                index = state.ordinal,
                value = state.fold(
                    ifIterationError = { error, tryAgain ->
                        StateUIInfo(
                            mood = Mood.Error,
                            icon = Icons.Default.Error,
                            title = dependencies
                                .strings
                                .mainCircleStateIterationError(error),
                            contextAction = StateUIInfo.ContextAction(
                                icon = Icons.Default.RestartAlt,
                                actionOrInProgress = tryAgain,
                            ),
                        )
                    },
                    ifWorking = {
                        StateUIInfo(
                            mood = Mood.Active(),
                            icon = null,
                            title = dependencies
                                .strings
                                .mainCircleStateWorking,
                        )
                    },
                    ifWaitingForLLMConfig = {
                        StateUIInfo(
                            mood = Mood.Error,
                            icon = Icons.Default.Link,
                            title = dependencies
                                .strings
                                .mainCircleStateWaitingForLLMConfig,
                            contextAction = StateUIInfo.ContextAction(
                                icon = Icons.Default.ChevronRight,
                                actionOrInProgress = model.openLLMConfig,
                            ),
                        )
                    },
                    ifWaitingForNewMemoryRecords = {
                        StateUIInfo(
                            mood = Mood.Neutral(),
                            icon = Icons.Default.HourglassEmpty,
                            title = dependencies
                                .strings
                                .mainCircleStateWaitingForNewMemoryRecords,
                        )
                    },
                )
            )
        }

    fun content(
        scope: SLazyTableScope,
    ) {
        scope.cell(
            key = "main_circle_state",
        ) {

            stateUiInfo
                .collectAsState()
                .value
                .StateContent(
                    label = "main_circle_state",
                    contentKey = IndexedValue<*>::index,
                    transitionSpec = TransitionSpec.remember(
                        showAlignment = Alignment.TopStart,
                    )
                ) { (val uiInfo = value) ->
                    FContext(
                        update = {
                            copy(
                                mood = uiInfo.mood,
                            )
                        }
                    ) {

                        Subtable {

                            SCell(
                                modifier = Modifier.weight(1f),
                            ) {
                                SPanel {
                                    SItem(
                                        topAccessory = {
                                            SText(
                                                text = dependencies.strings.mainCircleState,
                                            )
                                        },
                                        startAccessory = {
                                            uiInfo.icon.foldNullable(
                                                ifNull = {
                                                    LocalContentPaddingBox {
                                                        CircularProgressIndicator()
                                                    }
                                                },
                                                ifNotNull = { image ->
                                                    SIcon(
                                                        drawable = Drawable.Painter(
                                                            rememberVectorPainter(image)
                                                        )
                                                    )
                                                }
                                            )
                                        },
                                    ) {
                                        SText(
                                            uiInfo.title
                                        )
                                    }
                                }
                            }

                            uiInfo
                                .contextAction
                                ?.let { contextAction ->
                                    SCell {
                                        SButton(
                                            titleOrIcon = TitleOrIcon.Icon(
                                                Drawable.Painter(
                                                    rememberVectorPainter(
                                                        contextAction.icon,
                                                    ),
                                                ),
                                            ),
                                            actionOrElseOrDisabled = contextAction.actionOrInProgress.collectAsState().value,
                                        )
                                    }
                                }
                        }
                    }
                }
        }
    }
}