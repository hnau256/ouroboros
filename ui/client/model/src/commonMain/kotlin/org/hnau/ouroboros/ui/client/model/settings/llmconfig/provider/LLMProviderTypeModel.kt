package org.hnau.ouroboros.ui.client.model.settings.llmconfig.provider

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.ouroboros.dto.llm.LLMProviderConnectionConfig
import org.hnau.ouroboros.ui.client.model.settings.llmconfig.provider.type.DeepseekConfigModel
import org.hnau.ouroboros.ui.client.model.settings.llmconfig.provider.type.OllamaConfigModel
import org.hnau.ouroboros.ui.common.SettingsState

class LLMProviderTypeModel(
    scope: CoroutineScope,
    skeleton: Skeleton,
    dependencies: Dependencies,
) {

    @SealUp(
        variants = [
            Variant(type = DeepseekConfigModel::class),
            Variant(type = OllamaConfigModel::class),
        ],
    )
    interface Element {

        val configOrNull: StateFlow<LLMProviderConnectionConfig?>

        val goBackHandler: GoBackHandler

        companion object
    }

    @SealUp(
        variants = [
            Variant(type = DeepseekConfigModel.Skeleton::class),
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
    }

    @Serializable
    data class Skeleton(
        val type: LLMProviderTypeModelElementSkeleton,
    )

    val type: LLMProviderTypeModelElement = skeleton.type.fold(
        ifDeepseekConfigModelSkeleton = { deepseekSkeleton ->
            Element.deepseekConfigModel(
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

    val goBackHandler: GoBackHandler
        get() = type.goBackHandler

}