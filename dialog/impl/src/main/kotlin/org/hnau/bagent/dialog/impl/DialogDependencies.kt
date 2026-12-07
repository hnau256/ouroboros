package org.hnau.bagent.dialog.impl

import arrow.core.Either
import arrow.core.NonEmptyList
import kotlinx.serialization.KSerializer
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dialog.api.llm.LLMAnswerPart
import org.hnau.bagent.dialog.api.llm.LLMMessage
import org.hnau.bagent.dialog.api.llm.ToolDescriptor
import org.hnau.bagent.dialog.api.tool.ToolDefinition
import org.hnau.bagent.dialog.api.tool.ToolId
import org.hnau.bagent.dialog.impl.utils.toToolsMap
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.kotlin.KeyValue

internal class DialogDependencies<S>(
    val dbAccessor: DBAccessor,
    val stateSerializer: KSerializer<S>,
    val llm: suspend (messages: List<LLMMessage>, tools: List<ToolDescriptor>) -> Either<MarkDown, NonEmptyList<LLMAnswerPart>>,
    private val getToolsForDialog: suspend (S) -> List<KeyValue<ToolId, ToolDefinition<*, S, *, *, *, *>>>,
    val getIsDialogTerminatable: (S) -> Boolean,
) {

    suspend fun getTools(
        dialogState: S,
    ): Map<ToolId, ToolDefinition<*, S, *, *, *, *>> = getToolsForDialog(dialogState).toToolsMap()
}
