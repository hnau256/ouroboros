package org.hnau.ouroboros.ui.client.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.ouroboros.ui.client.model.LoggedModel
import org.hnau.ouroboros.ui.client.model.LoggedModelElement
import org.hnau.ouroboros.ui.client.model.fold
import org.hnau.ouroboros.ui.client.projector.settings.SettingsMainProjector
import org.hnau.ouroboros.ui.client.projector.settings.SettingsProjector
import org.hnau.commons.app.projector.stack.Content
import org.hnau.commons.app.projector.stack.StackProjectorTail
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant

class LoggedProjector(
    private val scope: CoroutineScope,
    private val model: LoggedModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        fun main(): MainProjector.Dependencies

        fun settings(): SettingsProjector.Dependencies
    }

    @SealUp(
        variants = [
            Variant(type = MainProjector::class),
            Variant(type = SettingsProjector::class),
        ],
    )
    interface Element {

        @Composable
        fun Content(
            contentPadding: PaddingValues,
        )

        companion object
    }

    private val tail: StateFlow<StackProjectorTail<Int, LoggedProjectorElement>> =
        StackProjectorTail(
            scope = scope,
            modelsStack = model.stack,
            extractKey = LoggedModelElement::ordinal,
            createProjector = { scope, model ->
                model.fold(
                    ifMainModel = { mainModel ->
                        Element.mainProjector(
                            scope = scope,
                            model = mainModel,
                            dependencies = dependencies.main(),
                        )
                    },
                    ifSettingsModel = { settingsModel ->
                        Element.settingsProjector(
                            scope = scope,
                            model = settingsModel,
                            dependencies = dependencies.settings(),
                        )
                    },
                )
            }
        )

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        tail.Content { elementProjector ->
            elementProjector.Content(
                contentPadding = contentPadding,
            )
        }
    }
}