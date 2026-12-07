package org.hnau.bagent.dialog.api.tool

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.commons.gen.fold.annotations.Fold

@Serializable
data class ToolState(
    val description: MarkDown,
    val type: Type,
) {

    @Serializable
    @Fold
    enum class Type {

        @SerialName("in_progress")
        InProgress,

        @SerialName("success")
        Success,

        @SerialName("error")
        Error,
    }
}
