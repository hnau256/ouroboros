package org.hnau.bagent.dto.dialog

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold
import kotlin.uuid.Uuid

@Fold
@Serializable
sealed interface UserDialog {

    @Serializable
    @SerialName("main_circle")
    data class MainCircle(
        val uuid: Uuid,
    ) : UserDialog
}
