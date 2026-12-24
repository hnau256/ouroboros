package org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrInProgressIfExecuting
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.dto.llm.LLMProviderConfig
import org.hnau.ouroboros.ui.client.model.NetworkErrorShower
import org.hnau.ouroboros.ui.client.model.invokeCatching
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider.type.DeepSeekConfigModel
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider.type.OllamaConfigModel
import org.hnau.ouroboros.ui.common.SettingsState

class LLMProviderTypeModel(
    scope: CoroutineScope,
    skeleton: Skeleton,
    dependencies: Dependencies,
    private val close: () -> Unit,
) {

    @SealUp(
        variants = [
            Variant(type = DeepSeekConfigModel::class),
            Variant(type = OllamaConfigModel::class),
        ],
    )
    interface Element {

        val configOrNull: StateFlow<LLMProviderConfig?>

        val goBackHandler: GoBackHandler

        companion object
    }

    @SealUp(
        variants = [
            Variant(type = DeepSeekConfigModel.Skeleton::class),
            Variant(type = OllamaConfigModel.Skeleton::class),
        ],
        serializable = true,
    )
    interface ElementSkeleton {

        companion object
    }

    @Pipe
    interface Dependencies {

        val settingsState: SettingsState

        val networkErrorShower: NetworkErrorShower
    }

    @Serializable
    data class Skeleton(
        val type: LLMProviderTypeModelElementSkeleton,
    )

    val type: LLMProviderTypeModelElement = skeleton.type.fold(
        ifDeepSeekConfigModelSkeleton = { deepseekSkeleton ->
            Element.deepSeekConfigModel(
                scope = scope,
                skeleton = deepseekSkeleton,
            )
        },
        ifOllamaConfigModelSkeleton = { ollamaSkeleton ->
            Element.ollamaConfigModel(
                scope = scope,
                skeleton = ollamaSkeleton,
            )
        }
    )

    val saveOrInProgressOrDisabled: StateFlow<ActionOrElse<Unit, CancelOrInProgress.InProgress>?> =
        type
            .configOrNull
            .flatMapWithScope(scope) { scope, configOrNull ->
                configOrNull.foldNullable(
                    ifNull = { null.toMutableStateFlowAsInitial() },
                    ifNotNull = { config ->
                        actionOrInProgressIfExecuting(scope) {
                            dependencies
                                .settingsState
                                .llmConnectionConfig
                                .setProvider
                                .invokeCatching(
                                    argument = config,
                                    networkErrorShower = dependencies.networkErrorShower,
                                )
                                .onSome { close() }
                        }
                    }
                )
            }

    val goBackHandler: GoBackHandler
        get() = type.goBackHandler

}