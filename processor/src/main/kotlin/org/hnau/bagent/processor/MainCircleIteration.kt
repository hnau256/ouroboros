package org.hnau.bagent.processor

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import org.hnau.bagent.dialog.api.DialogTools
import org.hnau.bagent.dialog.api.EmptyDialogTools
import org.hnau.bagent.dto.dialog.UserDialog
import org.hnau.bagent.memory.api.MemoryEdit
import org.hnau.bagent.memory.api.MemoryStorage
import kotlin.uuid.Uuid

internal suspend fun runMainCircleIteration(
    hasMainCircle: Flow<Boolean>,
    memory: MemoryStorage,
    startNewDialog: suspend (description: UserDialog, systemPrompts: List<String>, tools: DialogTools) -> Unit,
    strings: UsersProcessor.Strings,
) {
    hasMainCircle.first { hasMainCircle -> !hasMainCircle }
    val records = memory.getRecordsWithNew()
    startNewDialog(
        UserDialog.MainCircle(uuid = Uuid.random()),
        listOf(
            strings.mainCircleSystemPrompt,
            strings.mainCircleMemory(records.old, records.new),
        ),
        EmptyDialogTools,
    )
    memory.edit(records.new.map { record -> MemoryEdit.MarkOld(record.timestamp) })
    hasMainCircle.first { hasMainCircle -> hasMainCircle }
}
