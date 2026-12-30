package org.hnau.ouroboros.dialog.api.handler

import kotlinx.serialization.KSerializer
import org.hnau.ouroboros.dialog.api.DialogId
import org.hnau.ouroboros.dialog.api.processor.DialogSnapshot
import org.hnau.ouroboros.dialog.api.tool.DialogTool

class DialogHandler<D>(
    val stateSerializer: KSerializer<D>,
    val tools: suspend (state: D) -> List<DialogTool<D, *, *>>,
    val onDialogCompleted: suspend (
        dialogId: DialogId,
        snapshot: DialogSnapshot<D>,
    ) -> Unit,
)
