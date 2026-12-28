package org.hnau.ouroboros.ui.client.projector.attentions

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Mail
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
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.ouroboros.dto.markdown.MarkDown
import kotlin.time.Instant

class MessageAttentionProjector(
    private val timestamp: Instant,
    private val message: MarkDown,
    private val markAsRead: StateFlow<ActionOrElse<Unit, CancelOrInProgress.Cancel>>,
) {

    fun content(scope: SLazyTableScope) {
        scope.cell(key = timestamp) {
            FContext(
                update = {
                    copy(
                        mood = Mood.Active(),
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
                                        Drawable.Vector(Icons.Default.Mail)
                                    )
                                },
                            ) {
                                SText(message.text)
                            }
                        }
                    }
                    SCell {
                        SButton(
                            actionOrElseOrDisabled = markAsRead
                                .collectAsState()
                                .value,
                            titleOrIcon = TitleOrIcon.Icon(
                                Drawable.Vector(Icons.Default.Done),
                            ),
                        )
                    }
                }
            }
        }
    }
}
