package org.hnau.bagent.dialog.impl

import kotlinx.coroutines.CoroutineScope
import org.hnau.bagent.dialog.api.dialogs.DialogsProcessor
import org.hnau.bagent.dialog.api.tool.Tool
import org.hnau.bagent.db.utils.DBAccessor

suspend fun <S> createDBDialogsProcessor(
    scope: CoroutineScope,
    dbAccessor: DBAccessor,
    getToolsForDialog: suspend (S) -> List<Tool<*, *, *>>,
    getIsDialogTerminatable: (S) -> Boolean,
): DialogsProcessor<S> = TODO()