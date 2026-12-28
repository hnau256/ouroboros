package org.hnau.ouroboros.ui.client.projector.status

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mail
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import org.hnau.commons.app.projector.fractal.SButton
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.SItem
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.STextField
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTableScope
import org.hnau.commons.app.projector.fractal.table.lazy.Subtable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.uikit.actionOrCancel
import org.hnau.commons.app.projector.uikit.line.weight
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.app.projector.utils.collectAsMutableAccessor
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.ouroboros.ui.client.model.status.MessageModel

class MessageProjector(
    private val dependencies: Dependencies,
    private val model: MessageModel,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val messageForAgent: String = "Сообщение агенту",
    )

    fun content(
        scope: SLazyTableScope,
    ) {
        scope.cell(
            key = "message",
        ) {
            Subtable {

                val send: ActionOrElse<Unit, CancelOrInProgress.Cancel>?
                        by model.sendOrInProgressOrDisabled.collectAsState()

                SCell(
                    modifier = Modifier.weight(1f),
                ) {
                    SPanel {
                        SItem(
                            startAccessory = {
                                SIcon(
                                    Drawable.Painter(
                                        rememberVectorPainter(
                                            Icons.Default.Mail
                                        )
                                    )
                                )
                            },
                            topAccessory = {
                                SText(
                                    text = dependencies
                                        .strings
                                        .messageForAgent,
                                )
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
                                    autoCorrect = true,
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Send,
                                    showKeyboardOnFocus = true,
                                ),
                                onKeyboardAction = KeyboardActionHandler {
                                    send
                                        ?.actionOrCancel
                                        ?.onClick
                                        ?.invoke()
                                },
                                lineLimits = TextFieldLineLimits.SingleLine,
                            )
                        }
                    }
                }

                SCell {
                    SButton(
                        actionOrElseOrDisabled = send,
                        titleOrIcon = TitleOrIcon.Icon(
                            Drawable.Painter(
                                rememberVectorPainter(
                                    Icons.AutoMirrored.Filled.Send,
                                )
                            )
                        )
                    )
                }
            }
        }
    }
}