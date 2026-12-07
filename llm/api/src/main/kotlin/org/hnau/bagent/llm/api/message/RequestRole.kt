package org.hnau.bagent.llm.api.message

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold

@Fold
@Serializable
enum class RequestRole {

    @SerialName("system")
    System,

    @SerialName("user")
    User,
}
