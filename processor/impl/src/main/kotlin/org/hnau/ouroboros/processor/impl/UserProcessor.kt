package org.hnau.ouroboros.processor.impl

import arrow.core.nonEmptyListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.derivedStateFlowOf
import org.hnau.ouroboros.db.settings.Settings
import org.hnau.ouroboros.processor.api.utils.plusOrIncrease
import org.hnau.ouroboros.processor.api.attention.Attention
import org.hnau.ouroboros.processor.impl.circle.Mailbox
import org.hnau.ouroboros.processor.impl.circle.MainCircle
import kotlin.time.Instant

class UserProcessor internal constructor(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val settings: Settings

        val mailboxFactory: Mailbox.Factory

        val strings: Strings

        fun mailbox(
            factory: Mailbox.Factory,
        ): Mailbox.Dependencies

        fun mainCircle(
            mailbox: Mailbox,
            strings: MainCircle.Strings,
        ): MainCircle.Dependencies
    }

    data class Strings(
        internal val mainCircle: MainCircle.Strings = MainCircle.Strings(),
    )

    val settings: Settings
        get() = dependencies.settings

    val mailbox = Mailbox(
        scope = scope,
        dependencies = dependencies.mailbox(
            factory = dependencies.mailboxFactory,
        ),
    )

    val mainCircle = MainCircle(
        scope = scope,
        dependencies = dependencies.mainCircle(
            mailbox = mailbox,
            strings = dependencies.strings.mainCircle,
        ),
    )

    internal val attentions: StateFlow<Map<Instant, Attention>> = derivedStateFlowOf(scope) {
        val sources = nonEmptyListOf(
            mailbox.attentions.state,
            mainCircle.attentions.state
        )
        sources.tail.fold(
            initial = sources.head,
            operation = Map<Instant, Attention>::plusOrIncrease,
        )
    }
}
