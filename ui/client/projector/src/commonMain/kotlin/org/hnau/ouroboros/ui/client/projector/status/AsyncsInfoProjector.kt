package org.hnau.ouroboros.ui.client.projector.status

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Timer
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.SItem
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTableScope
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.instant
import org.hnau.ouroboros.ui.client.model.status.AsyncsInfoModel

class AsyncsInfoProjector(
    private val model: AsyncsInfoModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val asyncs: String = "Асинхронности",
    )

    fun content(
        scope: SLazyTableScope,
    ) {
        scope.cell(
            key = "asyncs_info",
        ) {
            val asyncsCount = model
                .asyncsCount
                .collectAsState()
                .value
            SPanel(
                modifier = Modifier.fillMaxWidth(),
                actionOrElseOrDisabled = ActionOrElse.instant {
                    model.openAsyncs()
                },
            ) {
                SItem(
                    startAccessory = {
                        SIcon(
                            Drawable.Vector(
                                Icons.Default.Timer,
                            )
                        )
                    },
                    topAccessory = {
                        SText(
                            text = dependencies
                                .strings
                                .asyncs,
                        )
                    },
                    endAccessory = {
                        SIcon(
                            Drawable.Vector(
                                Icons.Default.ChevronRight,
                            )
                        )
                    },
                ) {
                    SText(
                        text = asyncsCount.toString(),
                    )
                }
            }
        }
    }
}
