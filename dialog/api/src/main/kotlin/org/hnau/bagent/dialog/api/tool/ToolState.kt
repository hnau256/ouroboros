package org.hnau.bagent.dialog.api.tool

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.gen.fold.annotations.Fold

@Serializable
@Fold
sealed interface ToolState {

    val description: MarkDown

    @Serializable
    @SerialName("in_progress")
    data class InProgress(
        override val description: MarkDown,
    ) : ToolState

    @Serializable
    @SerialName("success")
    data class Success(
        override val description: MarkDown,
    ) : ToolState

    @Serializable
    @SerialName("error")
    data class Error(
        override val description: MarkDown,
    ) : ToolState
}
