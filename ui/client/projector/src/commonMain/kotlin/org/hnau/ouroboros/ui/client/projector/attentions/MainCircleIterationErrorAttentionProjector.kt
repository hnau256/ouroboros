package org.hnau.ouroboros.ui.client.projector.attentions

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.projector.fractal.SButton
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.SItem
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.context.FContext
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTableScope
import org.hnau.commons.app.projector.fractal.table.lazy.Subtable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.fractal.utils.Mood
import org.hnau.commons.app.projector.uikit.line.weight
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import kotlin.time.Instant

class MainCircleIterationErrorAttentionProjector(
    private val timestamp: Instant,
    private val error: String,
    private val tryAgain: StateFlow<ActionOrElse<Unit, CancelOrInProgress.Cancel>>,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val mainCircleStateIterationError: (error: String) -> String = { error ->
            "Ошибка итерации: $error"
        },
    )

    fun content(scope: SLazyTableScope) {
        scope.cell(key = timestamp) {
            FContext(
                update = {
                    copy(
                        mood = Mood.Error,
                    )
                }
            ) {
                Subtable {
                    SCell(
                        modifier = Modifier.weight(1f),
                    ) {
                        SPanel {
                            SItem(
                                startAccessory = {
                                    SIcon(
                                        Drawable.Vector(Icons.Default.Error)
                                    )
                                },
                            ) {
                                SText(
                                    dependencies
                                        .strings
                                        .mainCircleStateIterationError(error),
                                )
                            }
                        }
                    }
                    SCell {
                        SButton(
                            actionOrElseOrDisabled = tryAgain
                                .collectAsState()
                                .value,
                            titleOrIcon = TitleOrIcon.Icon(
                                Drawable.Vector(Icons.Default.RestartAlt),
                            ),
                        )
                    }
                }
            }
        }
    }
}
