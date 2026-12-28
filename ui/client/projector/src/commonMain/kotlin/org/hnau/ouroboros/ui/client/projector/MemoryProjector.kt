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

        val strings: Strings
    }

    data class Strings(
        val memory: String = "Память",
        val memoryEmpty: String = "Записи отсутствуют",
        val memoryRecordOld: String = "Старая запись",
        val memoryRecordNew: String = "Новая запись",
    )

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        val strings = dependencies.strings
        val records = model
            .records
            .collectAsState()
            .value
        SScreen(
            contentPadding = contentPadding,
            title = { SText(strings.memory) },
        ) {
            SLazyTable(
                orientation = Orientation.Vertical,
            ) {
                if (records.isEmpty()) {
                    cell(key = "memory_empty") {
                        SPanel(
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            SText(strings.memoryEmpty)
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
                                    ifOld = { strings.memoryRecordOld },
                                    ifNew = { strings.memoryRecordNew },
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
