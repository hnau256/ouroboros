package org.hnau.ouroboros.processor

import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.db.settings.Settings
import org.hnau.ouroboros.processor.circle.Mailbox
import org.hnau.ouroboros.processor.circle.MainCircle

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
        val mainCircle: MainCircle.Strings = MainCircle.Strings(),
    )

    val settings: Settings
        get() = dependencies.settings

    val mailbox = Mailbox(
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
}
