package org.hnau.bagent.processor

import kotlinx.coroutines.CoroutineScope
import org.hnau.bagent.db.settings.Settings
import org.hnau.bagent.processor.circle.Mailbox
import org.hnau.bagent.processor.circle.MainCircle
import org.hnau.commons.gen.pipe.annotations.Pipe

class UserProcessor internal constructor(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val settings: Settings

        val mailboxFactory: Mailbox.Factory

        fun mailbox(
            settings: Settings,
            factory: Mailbox.Factory,
        ): Mailbox.Dependencies

        fun mainCircle(
            mailbox: Mailbox,
        ): MainCircle.Dependencies
    }

    val settings: Settings
        get() = dependencies.settings

    val mailbox = Mailbox(
        dependencies = dependencies.mailbox(
            settings = dependencies.settings,
            factory = dependencies.mailboxFactory,
        ),
    )

    val mainCircle = MainCircle(
        scope = scope,
        dependencies = dependencies.mainCircle(
            mailbox = mailbox,
        ),
    )
}
