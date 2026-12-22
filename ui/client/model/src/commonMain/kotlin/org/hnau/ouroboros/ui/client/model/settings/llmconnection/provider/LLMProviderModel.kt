package org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.stack.NonEmptyStack
import org.hnau.commons.app.model.stack.SkeletonWithModel
import org.hnau.commons.app.model.stack.goBackHandler
import org.hnau.commons.app.model.stack.modelsOnly
import org.hnau.commons.app.model.stack.push
import org.hnau.commons.app.model.stack.withModels
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider.llmProviderChooseModelSkeleton
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider.type.DeepSeekConfigModel
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider.type.OllamaConfigModel

class LLMProviderModel(
    scope: CoroutineScope,
    private val skeleton: Skeleton,
    private val dependencies: Dependencies,
    private val close: () -> Unit,
) {

    @Pipe
    interface Dependencies {

        fun type(): LLMProviderTypeModel.Dependencies
    }

    @SealUp(
        variants = [
            Variant(type = LLMProviderChooseModel::class),
            Variant(type = LLMProviderTypeModel::class),
        ],
    )
    interface Element {

        val goBackHandler: GoBackHandler

        companion object
    }

    @SealUp(
        variants = [
            Variant(type = Unit::class, identifier = "llmProviderChooseModelSkeleton"),
            Variant(type = LLMProviderTypeModel.Skeleton::class),
        ],
        serializable = true,
    )
    interface ElementSkeleton {

        companion object
    }

    @Serializable
    data class Skeleton(
        val stack: MutableStateFlow<NonEmptyStack<LLMProviderModelElementSkeleton>> = NonEmptyStack(
            tail = ElementSkeleton.llmProviderChooseModelSkeleton,
        ).toMutableStateFlowAsInitial(),
    )

    private val stackWithModels: StateFlow<NonEmptyStack<SkeletonWithModel<LLMProviderModelElementSkeleton, LLMProviderModelElement>>> =
        skeleton
            .stack
            .withModels(
                scope = scope,
                getKey = LLMProviderModelElementSkeleton::ordinal,
            ) { modelScope, skeleton ->
                createModel(
                    modelScope = modelScope,
                    modelSkeleton = skeleton,
                )
            }

    private fun createModel(
        modelScope: CoroutineScope,
        modelSkeleton: LLMProviderModelElementSkeleton,
    ): LLMProviderModelElement = modelSkeleton.fold(
        ifLlmProviderChooseModelSkeleton = {
            Element.llmProviderChooseModel(
                onChoose = { type ->
                    skeleton.stack.push(
                        ElementSkeleton.llmProviderTypeModelSkeleton(
                            type = type.fold(
                                ifDeepSeek = {
                                    LLMProviderTypeModel.ElementSkeleton.deepSeekConfigModelSkeleton(
                                        DeepSeekConfigModel.Skeleton.createForNew()
                                    )
                                },
                                ifOllama = {
                                    LLMProviderTypeModel.ElementSkeleton.ollamaConfigModelSkeleton(
                                        OllamaConfigModel.Skeleton.createForNew()
                                    )
                                },
                            )
                        ),
                    )
                },
            )
        },
        ifLlmProviderTypeModelSkeleton = { type ->
            Element.llmProviderTypeModel(
                LLMProviderTypeModel(
                    scope = modelScope,
                    dependencies = dependencies.type(),
                    skeleton = type,
                    close = close,
                )
            )
        }
    )

    val stack: StateFlow<NonEmptyStack<LLMProviderModelElement>> =
        stackWithModels.modelsOnly(scope)

    val goBackHandler: GoBackHandler = stackWithModels
        .goBackHandler(
            scope = scope,
            extractGoBackHandler = LLMProviderModelElement::goBackHandler,
            updateSkeletonStack = skeleton.stack::value::set,
        )
        .mapState(scope) { goBackOrNull -> goBackOrNull ?: close }
}