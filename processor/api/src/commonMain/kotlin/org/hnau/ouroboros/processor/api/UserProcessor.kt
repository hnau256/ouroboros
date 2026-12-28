package org.hnau.ouroboros.processor.api

import kotlinx.coroutines.flow.StateFlow
import org.hnau.ouroboros.processor.api.attention.Attention
import org.hnau.ouroboros.processor.api.circle.Mailbox
import org.hnau.ouroboros.processor.api.circle.MainCircle
import org.hnau.ouroboros.processor.api.settings.UserSettings
import kotlin.time.Instant

data class UserProcessor(
    val settings: UserSettings,
    val mailbox: Mailbox,
    val mainCircle: MainCircle,
    val attentions: StateFlow<Map<Instant, Attention>>,
) {

    data class Strings(
        val mainCircle: MainCircle.Strings = MainCircle.Strings(),
    )

    companion object
}
