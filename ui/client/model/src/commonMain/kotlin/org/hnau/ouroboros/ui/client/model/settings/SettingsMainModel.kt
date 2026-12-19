package org.hnau.ouroboros.ui.client.model.settings

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.hnau.ouroboros.ui.client.model.settings.llmconfig.LLMConnectionConfigModel
import org.hnau.ouroboros.ui.common.LoggedState
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.app.model.messages.SharedMessagesHolder
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrInProgressIfExecuting
import org.hnau.remotestate.client.invokeCatching
import org.hnau.remotestate.common.CallError

class SettingsMainModel(
    scope: CoroutineScope,
    dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val settingsPageOpener: SettingsPageOpener

        val loggedState: LoggedState

        fun llmConnectionConfig(): LLMConnectionConfigModel.Tab.Dependencies
    }

    @SealUp(
        variants = [
            Variant(
                type = LLMConnectionConfigModel.Tab::class,
                identifier = "llmConnectionConfig",
            ),
        ],
        sealedInterfaceName = "SettingMainTab",
        wrappedValuePropertyName = "tab",
    )
    interface Tab {

        companion object
    }

    val tabs: List<Pair<SettingMainTab, () -> Unit>> = SettingsTab
        .entries
        .map { tab ->
            (val model = first, val createPageSkeleton = second) = tab.fold(
                ifLLMConfig = {
                    val model = Tab.llmConnectionConfig(
                        dependencies = dependencies.llmConnectionConfig(),
                        scope = scope,
                    )
                    val createPageSkeleton: () -> SettingsPageSkeleton = {
                        SettingsModel.ElementSkeleton.Page.llmConnectionConfig(
                            model.tab.createPageSkeleton()
                        )
                    }
                    model to createPageSkeleton
                }
            )
            val open = {
                val skeleton = createPageSkeleton()
                dependencies.settingsPageOpener.openSettingsPage(skeleton)
            }
            model to open
        }

    @Fold
    sealed interface Message {

        data class CallFailed(
            val error: CallError,
        ) : Message
    }

    private val messagesHolder: SharedMessagesHolder<Message> = SharedMessagesHolder()

    val messages: Flow<Message>
        get() = messagesHolder.messages

    val logout: StateFlow<ActionOrElse<Unit, CancelOrInProgress.InProgress>> =
        actionOrInProgressIfExecuting(scope) {
            dependencies
                .loggedState
                .logout
                .invokeCatching()
                .onLeft { error -> messagesHolder.sendMessage(Message.CallFailed(error)) }
        }

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}