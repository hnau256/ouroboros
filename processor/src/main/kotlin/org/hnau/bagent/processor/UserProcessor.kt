package org.hnau.bagent.processor

import kotlinx.coroutines.CoroutineScope
import org.hnau.bagent.db.settings.Settings
import org.hnau.bagent.processor.circle.Mailbox
import org.hnau.bagent.processor.circle.MainCircle
import org.hnau.commons.gen.pipe.annotations.Pipe

class UserProcessor internal constructor(
    scope: CoroutineScope,
    dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val settings: Settings

        val mailboxFactory: Mailbox.Factory

        val strings: Strings

        fun mailbox(
            settings: Settings,
            strings: Mailbox.Strings,
            factory: Mailbox.Factory,
        ): Mailbox.Dependencies

        fun mainCircle(
            mailbox: Mailbox,
            strings: MainCircle.Strings,
        ): MainCircle.Dependencies
    }

    data class Strings(
        val mailbox: Mailbox.Strings = Mailbox.Strings(),
        val mainCircle: MainCircle.Strings = MainCircle.Strings(),
    )

    private val mailbox = Mailbox(
        dependencies = dependencies.mailbox(
            settings = dependencies.settings,
            strings = dependencies.strings.mailbox,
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
