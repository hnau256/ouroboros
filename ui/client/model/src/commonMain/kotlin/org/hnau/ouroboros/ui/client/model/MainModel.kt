package org.hnau.ouroboros.ui.client.model

import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.ui.client.model.settings.SettingsModel

class MainModel(
    scope: CoroutineScope,
    skeleton: Skeleton,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val settingsOpener: SettingsModel.Opener
    }

    @Serializable
    /*data*/ class Skeleton

    fun openSettings() {
        dependencies
            .settingsOpener
            .openSettings()
    }

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}
