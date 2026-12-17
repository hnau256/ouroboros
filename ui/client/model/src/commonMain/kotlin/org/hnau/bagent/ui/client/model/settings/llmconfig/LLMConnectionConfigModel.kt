package org.hnau.bagent.ui.client.model.settings.llmconfig

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.ui.common.SettingsState
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.app.model.messages.SharedMessagesHolder
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.getOrInit
import org.hnau.commons.kotlin.toAccessor
import org.hnau.remotestate.common.CallError

class LLMConnectionConfigModel(
    scope: CoroutineScope,
    dependencies: Dependencies,
    skeleton: Skeleton,
) {

    class Tab(
        scope: CoroutineScope,
        private val skeleton: Skeleton,
        private val dependencies: Dependencies,
    ) {

        @Pipe
        interface Dependencies {

            val settingsState: SettingsState

            fun page(): LLMConnectionConfigModel.Dependencies
        }

        @Serializable
        data class Skeleton(
            var page: LLMConnectionConfigModel.Skeleton? = null,
        )

        val llmConnectionConfig: StateFlow<LLMConnectionConfig?>
            get() = dependencies.settingsState.llmConnectionConfig.current.state

        fun createPage(
            scope: CoroutineScope,
        ): LLMConnectionConfigModel = LLMConnectionConfigModel(
            scope = scope,
            dependencies = dependencies.page(),
            skeleton = skeleton::page
                .toAccessor()
                .getOrInit { LLMConnectionConfigModel.Skeleton() }
        )
    }

    @Pipe
    interface Dependencies {

        val settingsState: SettingsState
    }

    @Serializable
    /*data*/ class Skeleton()

    @Fold
    sealed interface Message {

        data class CallFailed(
            val error: CallError,
        ) : Message
    }

    private val messagesHolder: SharedMessagesHolder<Message> = SharedMessagesHolder()

    val messages: Flow<Message>
        get() = messagesHolder.messages

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}