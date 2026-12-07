package org.hnau.bagent.processor

import arrow.core.NonEmptyList
import arrow.core.nonEmptyListOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import org.hnau.bagent.dto.dialog.UserDialog
import org.hnau.bagent.llm.api.message.Message
import org.hnau.bagent.llm.api.message.RequestMessage
import org.hnau.bagent.llm.api.message.RequestRole
import org.hnau.bagent.memory.api.MemoryEdit
import org.hnau.bagent.memory.api.MemoryStorage
import kotlin.uuid.Uuid

internal suspend fun runMainCircleIteration(
    hasMainCircle: Flow<Boolean>,
    memory: MemoryStorage,
    startNewDialog: suspend (description: UserDialog, initialMessages: NonEmptyList<RequestMessage>) -> Unit,
    strings: UsersProcessor.Strings,
) {
    hasMainCircle.first { hasMainCircle -> !hasMainCircle }
    val records = memory.getRecordsWithNew()
    startNewDialog(
        UserDialog.MainCircle(uuid = Uuid.random()),
        nonEmptyListOf(
            systemMessage(strings.mainCircleSystemPrompt),
            systemMessage(strings.mainCircleMemory(records.old, records.new)),
        ),
    )
    memory.edit(records.new.map { record -> MemoryEdit.MarkOld(record.timestamp) })
    hasMainCircle.first { hasMainCircle -> hasMainCircle }
}

private fun systemMessage(
    text: String,
): RequestMessage = RequestMessage(
    parts = nonEmptyListOf(Message(text)),
    role = RequestRole.System,
)
