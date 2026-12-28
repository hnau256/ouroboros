package org.hnau.ouroboros.ui.client.projector

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.app.projector.fractal.SElements
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cells
import org.hnau.commons.app.projector.uikit.state.NullableStateContent
import org.hnau.commons.app.projector.uikit.transition.TransitionSpec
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
        SScreen(
            contentPadding = contentPadding,
            title = { SText(strings.memory) },
        ) {
            model
                .records
                .collectAsState()
                .value
                .NullableStateContent(
                    transitionSpec = TransitionSpec.rememberCrossfade(),
                    nullContent = {
                        Box(
                            contentAlignment = Alignment.Center,
                        ) {
                            SPanel {
                                SText(strings.memoryEmpty)
                            }
                        }
                    },
                ) { nonEmptyRecordsStateFlow ->
                    val nonEmptyRecords by nonEmptyRecordsStateFlow.collectAsState()
                    SLazyTable(
                        orientation = Orientation.Vertical,
                    ) {
                        cells(
                            items = nonEmptyRecords,
                            key = { record -> record.content },
                        ) { record ->
                            SPanel {
                                SElements {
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
}
