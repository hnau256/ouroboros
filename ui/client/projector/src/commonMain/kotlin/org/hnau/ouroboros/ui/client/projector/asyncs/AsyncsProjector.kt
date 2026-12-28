package org.hnau.ouroboros.ui.client.projector.asyncs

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
import org.hnau.ouroboros.ui.client.model.asyncs.AsyncsModel

class AsyncsProjector(
    scope: CoroutineScope,
    private val model: AsyncsModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings
    }

    data class Strings(
        val asyncs: String = "Асинхронности",
        val asyncsEmpty: String = "Асинхронности отсутствуют",
    )

    @Composable
    internal fun Content(
        contentPadding: PaddingValues,
    ) {
        val strings = dependencies.strings
        val asyncs = model
            .asyncs
            .collectAsState()
            .value
        SScreen(
            contentPadding = contentPadding,
            title = { SText(strings.asyncs) },
        ) {
            SLazyTable(
                orientation = Orientation.Vertical,
            ) {
                if (asyncs.isEmpty()) {
                    cell(key = "asyncs_empty") {
                        SPanel(
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            SText(strings.asyncsEmpty)
                        }
                    }
                } else {
                    cells(
                        items = asyncs.entries.toList(),
                        key = { (val id = key) -> id.id.toString() },
                    ) { (val async = value) ->
                        SPanel(
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            SText(
                                text = async.description.text,
                            )
                            SText(
                                text = async.toolId.id,
                            )
                            SText(
                                text = async.arguments.text,
                            )
                        }
                    }
                }
            }
        }
    }
}
