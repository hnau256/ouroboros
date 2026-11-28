package org.hnau.bagent.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import org.hnau.bagent.ui.client.model.LoggedModel
import org.hnau.commons.app.projector.fractal.SButton
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.uikit.bubble.BubblesShower
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.remotestate.utils.ui.toBubble

class LoggedProjector(
    scope: CoroutineScope,
    private val model: LoggedModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val localization: Localization

        val bubblesShower: BubblesShower
    }

    init {
        model
            .errors
            .onEach { error ->
                dependencies.bubblesShower.showBubble(
                    error.toBubble(callErrorMessage = dependencies.localization.connectionError),
                )
            }
            .launchIn(scope)
    }

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        SScreen(
            contentPadding = contentPadding,
            title = { SText(dependencies.localization.appName) },
        ) {
            SLazyTable(
                orientation = Orientation.Vertical,
            ) {
                cell(key = "logout") {
                    SButton(
                        modifier = Modifier.fillMaxWidth(),
                        actionOrElseOrDisabled = model.logout.collectAsState().value,
                        titleOrIcon = TitleOrIcon.Title(dependencies.localization.logout),
                    )
                }
            }
        }
    }
}
