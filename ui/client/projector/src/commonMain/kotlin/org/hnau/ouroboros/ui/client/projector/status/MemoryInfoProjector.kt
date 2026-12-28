package org.hnau.ouroboros.ui.client.projector.status

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.ChevronRight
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
import org.hnau.ouroboros.ui.client.model.status.MemoryInfoModel
import org.hnau.ouroboros.ui.client.projector.Localization

class MemoryInfoProjector(
    private val model: MemoryInfoModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val localization: Localization
    }

    fun content(
        scope: SLazyTableScope,
    ) {
        scope.cell(
            key = "memory_info",
        ) {
            val recordsCount = model
                .recordsCount
                .collectAsState()
                .value
            SPanel(
                modifier = Modifier.fillMaxWidth(),
                actionOrElseOrDisabled = ActionOrElse.instant {
                    model.openMemory()
                },
            ) {
                SItem(
                    startAccessory = {
                        SIcon(
                            Drawable.Vector(
                                Icons.AutoMirrored.Filled.List,
                            )
                        )
                    },
                    topAccessory = {
                        SText(
                            text = dependencies
                                .localization
                                .memory,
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
                        text = recordsCount.toString(),
                    )
                }
            }
        }
    }
}
