package org.hnau.bagent.dialog.impl.utils

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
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
    @SerialName("success")
    data class Success(
        val result: JsonElement,
    ) : DBToolState

    @Serializable
    @SerialName("error")
    data class Error(
        val error: JsonElement,
    ) : DBToolState

    @Serializable
    @SerialName("system_error")
    data class SystemError(
        val message: String,
    ) : DBToolState
}
