package org.hnau.ouroboros.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.utils.Orientation

@Composable
internal fun MessageScreen(
    contentPadding: PaddingValues,
    title: String,
    lines: List<String>,
) {
    SScreen(
        contentPadding = contentPadding,
        title = { SText(title) },
    ) {
        SLazyTable(
            orientation = Orientation.Vertical,
        ) {
            cell {
                SPanel(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    lines.forEach { line -> SText(line) }
                }
            }
        }
    }
}
