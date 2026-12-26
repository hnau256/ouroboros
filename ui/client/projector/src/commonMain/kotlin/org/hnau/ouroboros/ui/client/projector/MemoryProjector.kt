package org.hnau.ouroboros.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.fractal.table.lazy.cells
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.processor.api.memory.fold
import org.hnau.ouroboros.ui.client.model.memory.MemoryModel

class MemoryProjector(
    scope: CoroutineScope,
    private val model: MemoryModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val localization: Localization
    }

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        val localization = dependencies.localization
        val records = model
            .records
            .collectAsState()
            .value
        SScreen(
            contentPadding = contentPadding,
            title = { SText(localization.memory) },
        ) {
            SLazyTable(
                orientation = Orientation.Vertical,
            ) {
                if (records.isEmpty()) {
                    cell(key = "memory_empty") {
                        SPanel(
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            SText(localization.memoryEmpty)
                        }
                    }
                } else {
                    cells(
                        items = records,
                    ) { record ->
                        SPanel(
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            SText(
                                text = record.age.fold(
                                    ifOld = { localization.memoryRecordOld },
                                    ifNew = { localization.memoryRecordNew },
                                )
                            )
                            SText(record.content)
                        }
                    }
                }
            }
        }
    }
}
