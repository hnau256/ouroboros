package org.hnau.bagent.dialog.impl

import arrow.core.Either
import kotlinx.serialization.KSerializer
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dialog.api.tool.ToolDefinition
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.llm.api.LLM
import org.hnau.bagent.llm.api.tool.ToolId
import org.hnau.commons.kotlin.KeyValue

internal class DialogEnvironment<D>(
    val dbAccessor: DBAccessor,
    val descriptionSerializer: KSerializer<D>,
    val llm: LLM,
    val getLLMConnectionConfig: suspend (D) -> Either<MarkDown, LLMConnectionConfig>,
    val getToolsForDialog: suspend (D) -> List<KeyValue<ToolId, ToolDefinition<*, *, *, *, *>>>,
)
