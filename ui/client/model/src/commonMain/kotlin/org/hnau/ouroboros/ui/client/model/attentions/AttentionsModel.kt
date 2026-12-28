package org.hnau.ouroboros.ui.client.model.attentions

import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Timestamped
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrCancelIfExecuting
import org.hnau.commons.kotlin.coroutines.flow.state.mapReusable
import org.hnau.commons.kotlin.coroutines.flow.state.stickNotNull
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.ui.client.model.NetworkErrorShower
import org.hnau.ouroboros.ui.client.model.invokeCatching
import org.hnau.ouroboros.ui.client.model.settings.SettingsOpener
import org.hnau.ouroboros.ui.client.model.settings.SettingsTab
import org.hnau.ouroboros.ui.client.model.status.StatusOpener
import org.hnau.ouroboros.ui.common.AttentionState
import org.hnau.ouroboros.ui.common.LoggedState
import org.hnau.ouroboros.ui.common.fold

class AttentionsModel(
    private val scope: CoroutineScope,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val loggedState: LoggedState

        val networkErrorShower: NetworkErrorShower

        val settingsOpener: SettingsOpener

        val statusOpener: StatusOpener
    }

    @Fold
    sealed interface Attention {

        data class Message(
            val message: MarkDown,
            val markAsRead: StateFlow<ActionOrElse<Unit, CancelOrInProgress.Cancel>>,
        ) : Attention

        data class MainCircleIterationError(
            val error: String,
            val tryAgain: StateFlow<ActionOrElse<Unit, CancelOrInProgress.Cancel>>,
        ) : Attention

        data class LLMConnectionIsNotConfigured(
            val openLLMConfig: () -> Unit,
        ) : Attention
    }

    val attentions: StateFlow<StateFlow<NonEmptyList<Timestamped<Attention>>>?> =
        dependencies
            .loggedState
            .attentions
            .state
            .mapReusable(
                scope = scope,
            ) { attentions ->
                attentions
                    .map { (val timestamp = key, val attention = value) ->
                        Timestamped(
                            timestamp = timestamp,
                            value = getOrPutItem(
                                key = timestamp,
                                build = { itemScope ->
                                    attention.toAttention(
                                        itemScope = itemScope,
                                    )
                                },
                            ),
                        )
                    }
                    .sortedBy(Timestamped<*>::timestamp)
                    .toNonEmptyListOrNull()
            }
            .stickNotNull(
                scope = scope,
            )

    private fun AttentionState.toAttention(
        itemScope: CoroutineScope,
    ): Attention = fold(
        ifMessage = { message, markAsRead ->
            Attention.Message(
                message = message,
                markAsRead = actionOrCancelIfExecuting(itemScope) {
                    markAsRead.invokeCatching(dependencies.networkErrorShower)
                },
            )
        },
        ifLLMConnectionIsNotConfigured = {
            Attention.LLMConnectionIsNotConfigured(
                openLLMConfig = {
                    dependencies
                        .settingsOpener
                        .openSettings(SettingsTab.LLMConfig)
                },
            )
        },
        ifMainCircleIterationError = { error, tryAgain ->
            Attention.MainCircleIterationError(
                error = error,
                tryAgain = actionOrCancelIfExecuting(itemScope) {
                    tryAgain.invokeCatching(dependencies.networkErrorShower)
                },
            )
        },
    )

    fun openStatus() {
        dependencies.statusOpener.openStatus()
    }

    fun openSettings() {
        dependencies.settingsOpener.openSettings(null)
    }

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}
