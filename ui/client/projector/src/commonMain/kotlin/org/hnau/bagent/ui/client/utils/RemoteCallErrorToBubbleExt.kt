package org.hnau.bagent.ui.client.utils

import org.hnau.bagent.ui.client.projector.Localization
import org.hnau.bagent.ui.client.model.utils.RemoteCallError
import org.hnau.bagent.ui.client.model.utils.fold
import org.hnau.commons.app.projector.uikit.bubble.Bubble

inline fun <E> RemoteCallError<E>.toBubble(
    localization: Localization,
    extractDomainErrorMessage: (E) -> String,
): Bubble = this
    .fold(
        ifCall = { localization.connectionError },
        ifDomain = extractDomainErrorMessage,
    )
    .let(::Bubble)

fun RemoteCallError<Nothing>.toBubble(
    localization: Localization,
): Bubble = toBubble(
    localization = localization,
    extractDomainErrorMessage = { "" },
)