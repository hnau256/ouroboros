package org.hnau.ouroboros.ui.client.model.settings

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrInProgressIfExecuting
import org.hnau.ouroboros.ui.client.model.NetworkErrorShower
import org.hnau.ouroboros.ui.client.model.invokeCatching
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.LLMConnectionModel
import org.hnau.ouroboros.ui.client.model.settings.maincircle.MainCircleUserPromptModel
import org.hnau.ouroboros.ui.common.LoggedState

class SettingsMainModel(
    scope: CoroutineScope,
    dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val settingsPageOpener: SettingsPageOpener

        val loggedState: LoggedState

        val networkErrorShower: NetworkErrorShower

        fun llmConnectionConfig(): LLMConnectionModel.Tab.Dependencies

        fun mainCircleUserPrompt(): MainCircleUserPromptModel.Tab.Dependencies
    }

    @SealUp(
        variants = [
            Variant(type = LLMConnectionModel.Tab::class),
            Variant(type = MainCircleUserPromptModel.Tab::class),
        ],
    )
    interface Tab {

        companion object
    }

    val tabs: List<Pair<SettingsMainModelTab, () -> Unit>> = SettingsTab
        .entries
        .map { tab ->
            (val model = first, val createPageSkeleton = second) = tab.fold(
                ifLLMConfig = {
                    val model = Tab.llmConnectionModelTab(
                        dependencies = dependencies.llmConnectionConfig(),
                        scope = scope,
                    )
                    val createPageSkeleton: () -> SettingsModelElementSkeletonPage = {
                        SettingsModel.ElementSkeleton.Page.llmConnectionModelSkeleton(
                            model.tab.createPageSkeleton()
                        )
                    }
                    model to createPageSkeleton
                },
                ifMainCircleUserPrompt = {
                    val model = Tab.mainCircleUserPromptModelTab(
                        dependencies = dependencies.mainCircleUserPrompt(),
                        scope = scope,
                    )
                    val createPageSkeleton: () -> SettingsModelElementSkeletonPage = {
                        SettingsModel.ElementSkeleton.Page.mainCircleUserPromptModelSkeleton(
                            model.tab.createPageSkeleton()
                        )
                    }
                    model to createPageSkeleton
                },
            )
            val open = {
                val skeleton = createPageSkeleton()
                dependencies.settingsPageOpener.openSettingsPage(skeleton)
            }
            model to open
        }

    val logout: StateFlow<ActionOrElse<Unit, CancelOrInProgress.InProgress>> =
        actionOrInProgressIfExecuting(scope) {
            dependencies
                .loggedState
                .settings
                .logout
                .invokeCatching(dependencies.networkErrorShower)
        }

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}