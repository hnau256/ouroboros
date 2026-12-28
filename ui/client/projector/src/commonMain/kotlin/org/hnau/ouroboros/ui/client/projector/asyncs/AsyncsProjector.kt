package org.hnau.ouroboros.ui.client.projector.asyncs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Construction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.app.projector.fractal.SElements
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.STagged
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.padding.LocalContentPaddingBox
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.fractal.table.lazy.cells
import org.hnau.commons.app.projector.uikit.state.NullableStateContent
import org.hnau.commons.app.projector.uikit.transition.TransitionSpec
import org.hnau.commons.app.projector.utils.Drawable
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
        SScreen(
            contentPadding = contentPadding,
            title = { SText(strings.asyncs) },
        ) {

            val asyncs = model
                .asyncs
                .collectAsState()
                .value
                .NullableStateContent(
                    transitionSpec = TransitionSpec.rememberCrossfade(),
                    nullContent = {
                        Box(
                            contentAlignment = Alignment.Center,
                        ) {
                            SPanel {
                                SText(strings.asyncsEmpty)
                            }
                        }
                    },
                ) { nonEmptyAsyncsStateFlow ->
                    val nonEmptyAsyncs by nonEmptyAsyncsStateFlow.collectAsState()
                    SLazyTable(
                        orientation = Orientation.Vertical,
                    ) {
                        cells(
                            items = nonEmptyAsyncs,
                            key = { (val id = key) -> id.id.toString() },
                        ) { (val async = value) ->
                            SPanel {
                                SElements {
                                    Box {
                                        STagged(
                                            tag = {
                                                SIcon(
                                                    Drawable.Painter(
                                                        rememberVectorPainter(
                                                            Icons.Default.Construction,
                                                        )
                                                    )
                                                )
                                            },
                                            value = {
                                                SText(
                                                    text = async.toolId.id,
                                                )
                                            },
                                        )
                                    }
                                    SText(
                                        text = async.description.text,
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
}
