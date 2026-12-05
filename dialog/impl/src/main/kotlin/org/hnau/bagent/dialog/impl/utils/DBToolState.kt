package org.hnau.bagent.dialog.impl.utils

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import org.hnau.bagent.dialog.api.llm.LLMMessage
import org.hnau.bagent.dialog.api.tool.ToolState
import org.hnau.commons.gen.fold.annotations.Fold

@Serializable
@Fold
sealed interface DBToolState {

    @Serializable
    @SerialName("in_progress")
    data class InProgress(
        val state: JsonElement,
    ) : DBToolState

    @Serializable
    @SerialName("result")
    data class Result(
        val type: Type
    ) : DBToolState {

        @Fold
        @Serializable
        sealed interface Type {

            @Serializable
            @SerialName("success")
            data class Success(
                val result: JsonElement,
            ) : Type

            @Serializable
            @SerialName("error")
            data class Error(
                val error: String,
            ) : Type
        }
    }
}
internal fun DBToolState.toToolState(): ToolState = when (this) {
    is DBToolState.InProgress -> ToolState.InProgress
    is DBToolState.Result -> when (type) {
        is DBToolState.Result.Type.Success -> ToolState.Success
        is DBToolState.Result.Type.Error -> ToolState.Error
    }
}

internal fun DBToolState.toLLMToolResult(): LLMMessage.ToolResult.Result? = when (this) {
    is DBToolState.InProgress -> null
    is DBToolState.Result -> when (val type = type) {
        is DBToolState.Result.Type.Success -> LLMMessage.ToolResult.Result.Success(
            output = type.result.toString(),
        )

        is DBToolState.Result.Type.Error -> LLMMessage.ToolResult.Result.Error(
            error = type.error,
        )
    }
}
