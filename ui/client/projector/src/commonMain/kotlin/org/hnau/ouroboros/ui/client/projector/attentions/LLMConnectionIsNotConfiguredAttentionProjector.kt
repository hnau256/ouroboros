package org.hnau.ouroboros.ui.client.projector.attentions

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Link
import androidx.compose.ui.Modifier
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.SItem
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.context.FContext
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTableScope
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.fractal.utils.Mood
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.instant
import kotlin.time.Instant

class LLMConnectionIsNotConfiguredAttentionProjector(
    private val timestamp: Instant,
    private val openLLMConfig: () -> Unit,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val llmConnectionIsNotConfigured: String = "Подключение к LLM не настроено",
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
                SPanel(
                    modifier = Modifier.fillMaxWidth(),
                    actionOrElseOrDisabled = ActionOrElse.instant(openLLMConfig),
                ) {
                    SItem(
                        startAccessory = {
                            SIcon(
                                Drawable.Vector(Icons.Default.Link)
                            )
                        },
                        endAccessory = {
                            SIcon(
                                Drawable.Vector(Icons.Default.ChevronRight)
                            )
                        },
                    ) {
                        SText(dependencies.strings.llmConnectionIsNotConfigured)
                    }
                }
            }
        }
    }
}
