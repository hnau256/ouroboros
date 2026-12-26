package org.hnau.ouroboros.ui.client.model.settings.maincircle

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrInProgressIfExecuting
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.dto.user.UserPrompt
import org.hnau.ouroboros.ui.client.model.NetworkErrorShower
import org.hnau.ouroboros.ui.client.model.invokeCatching
import org.hnau.ouroboros.ui.common.LoggedState
import org.hnau.ouroboros.ui.common.SettingsState

class MainCircleUserPromptModel(
    scope: CoroutineScope,
    skeleton: Skeleton,
    private val dependencies: Dependencies,
    private val close: () -> Unit,
) {

    @Pipe
    interface Dependencies {

        val loggedState: LoggedState

        val networkErrorShower: NetworkErrorShower
    }

    @Serializable
    data class Skeleton(
        val prompt: MutableStateFlow<String> = "".toMutableStateFlowAsInitial(),
    ) {

        companion object {

            fun create(
                prompt: UserPrompt?,
            ): Skeleton = Skeleton(
                prompt = prompt
                    ?.markDown
                    ?.text
                    .orEmpty()
                    .toMutableStateFlowAsInitial(),
            )
        }
    }

    val input: MutableStateFlow<String> = skeleton.prompt

    val save: StateFlow<ActionOrElse<Unit, CancelOrInProgress.InProgress>> =
        actionOrInProgressIfExecuting(scope) {
            dependencies
                .loggedState
                .settings
                .mainCircleUserPrompt
                .update
                .invokeCatching(
                    argument = input
                        .value
                        .trim()
                        .takeIf(String::isNotEmpty)
                        ?.let(::MarkDown)
                        ?.let(::UserPrompt),
                    networkErrorShower = dependencies.networkErrorShower,
                )
                .onSome { close() }
        }

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler

    class Tab(
        val scope: CoroutineScope,
        private val dependencies: Dependencies,
    ) {

        @Pipe
        interface Dependencies {

            val settingsState: SettingsState
        }

        val prompt: StateFlow<UserPrompt?> = dependencies
            .settingsState
            .mainCircleUserPrompt
            .current
            .state

        fun createPageSkeleton(): Skeleton = Skeleton.create(
            prompt = dependencies
                .settingsState
                .mainCircleUserPrompt
                .current
                .state
                .value,
        )
    }
}
