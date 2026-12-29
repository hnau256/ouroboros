package org.hnau.ouroboros.processor.impl

import arrow.core.nonEmptyListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.derivedStateFlowOf
import org.hnau.ouroboros.db.settings.Setting
import org.hnau.ouroboros.db.settings.Settings
import org.hnau.ouroboros.processor.api.UserProcessor
import org.hnau.ouroboros.processor.api.attention.Attention
import org.hnau.ouroboros.processor.api.circle.MainCircle
import org.hnau.ouroboros.processor.api.settings.UserSetting
import org.hnau.ouroboros.processor.api.settings.UserSettings
import org.hnau.ouroboros.processor.api.utils.plusOrIncrease
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKeyAllocator
import org.hnau.ouroboros.processor.impl.circle.MailboxImpl
import org.hnau.ouroboros.processor.impl.circle.MainCircleImpl
import org.hnau.ouroboros.processor.impl.storage.UserAsyncsStorage
import org.hnau.ouroboros.processor.impl.storage.UserEventsStorage
import org.hnau.ouroboros.processor.impl.storage.UserMessagesStorage
import kotlin.time.Instant

internal class UserProcessorImpl(
    scope: CoroutineScope,
    dependencies: Dependencies,
) {

    @Pipe
    internal interface Dependencies {

        val settings: Settings

        val messagesStorage: UserMessagesStorage

        val asyncsStorage: UserAsyncsStorage

        val eventsStorage: UserEventsStorage

        val asciiKeyAllocator: AsciiKeyAllocator

        val strings: UserProcessor.Strings

        fun mailbox(): MailboxImpl.Dependencies

        fun mainCircle(
            mailbox: MailboxImpl,
            strings: MainCircle.Strings,
        ): MainCircleImpl.Dependencies
    }

    private val mailbox = MailboxImpl(
        scope = scope,
        dependencies = dependencies.mailbox(),
    )

    private val mainCircle = MainCircleImpl(
        scope = scope,
        dependencies = dependencies.mainCircle(
            mailbox = mailbox,
            strings = dependencies.strings.mainCircle,
        ),
    )

    private val attentions: StateFlow<Map<Instant, Attention>> = derivedStateFlowOf(scope) {
        val sources = nonEmptyListOf(
            mailbox.api.attentions.state,
            mainCircle.api.attentions.state,
        )
        sources.tail.fold(
            initial = sources.head,
            operation = Map<Instant, Attention>::plusOrIncrease,
        )
    }

    val api: UserProcessor = UserProcessor(
        settings = dependencies.settings.toUserSettings(),
        mailbox = mailbox.api,
        mainCircle = mainCircle.api,
        attentions = attentions,
    )
}

private fun Settings.toUserSettings(): UserSettings = UserSettings(
    llmConnectionConfig = llmConnectionConfig.toUserSetting(),
    mainCircleUserPrompt = mainCircleUserPrompt.toUserSetting(),
)

private fun <T> Setting<T>.toUserSetting(): UserSetting<T> = UserSetting(
    value = value,
    update = { newValue ->
        this@toUserSetting.update { _ -> newValue to Unit }
    },
)
