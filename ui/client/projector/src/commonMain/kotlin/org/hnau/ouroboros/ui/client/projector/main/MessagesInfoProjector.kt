package org.hnau.ouroboros.ui.client.projector.main

import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTableScope
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.ui.client.model.main.MessagesInfoModel
import org.hnau.ouroboros.ui.client.projector.Localization

class MessagesInfoProjector(
    private val model: MessagesInfoModel,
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
            key = "messages_info",
        ) {
            TODO("Clickable (open messages) SItem with count (Mood.Active if has unread messages)")
        }
    }
}