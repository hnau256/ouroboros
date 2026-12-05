package org.hnau.bagent.dialog.api.tool

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold

@Serializable
@Fold
enum class ToolState {

    @SerialName("in_progress")
    InProgress,

    @SerialName("success")
    Success,

    @SerialName("error")
    Error,
}
