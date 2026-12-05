package org.hnau.bagent.dialog.api.tool

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import org.hnau.commons.gen.fold.annotations.Fold


@Serializable
@Fold
sealed interface ToolState {

    @Serializable
    @SerialName("in_progress")
    data class InProgress(
        val state: JsonElement,
    ) : ToolState

    @Serializable
    @SerialName("result")
    data class Result(
        val type: Type
    ) : ToolState {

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