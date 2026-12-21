package org.hnau.ouroboros.ui.client.model.settings.llmconnection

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
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.fold
import org.hnau.commons.kotlin.foldNullable
import org.hnau.ouroboros.dto.llm.LLMProviderConfig
import org.hnau.ouroboros.dto.llm.ModelId
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.main.LLMConnectionMainModel
import org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider.LLMProviderModel
import org.hnau.ouroboros.ui.common.SettingsState
import org.hnau.ouroboros.ui.common.fold

class LLMConnectionModel(
    scope: CoroutineScope,
    private val skeleton: Skeleton,
    private val dependencies: Dependencies,
    goBack: () -> Unit,
) {

    data class Tab(
        val scope: CoroutineScope,
        private val dependencies: Dependencies,
    ) {

        @Pipe
        interface Dependencies {

            val settingsState: SettingsState

            fun page(): LLMProviderModel.Dependencies
        }

        fun createPageSkeleton(): Skeleton = Skeleton()

        val llmConnectionConfig: StateFlow<KeyValue<LLMProviderConfig, ModelId?>?> =
            dependencies
                .settingsState
                .llmConnectionConfig
                .connection
                .state
                .flatMapWithScope(scope) { scope, connectionOrNull ->
                    connectionOrNull.foldNullable(
                        ifNull = { null.toMutableStateFlowAsInitial() },
                        ifNotNull = { connection ->
                            val modelId: StateFlow<ModelId?> = connection
                                .models
                                .state
                                .flatMapWithScope(scope) { scope, modelsOrLoading ->
                                    modelsOrLoading.fold(
                                        ifLoading = { null.toMutableStateFlowAsInitial() },
                                        ifReady = { modelsOrError ->
                                            modelsOrError.fold(
                                                ifError = { _, _ ->
                                                    null.toMutableStateFlowAsInitial()
                                                },
                                                ifModels = { models ->
                                                    models.fold<_, StateFlow<ModelId?>>(
                                                        initial = null.toMutableStateFlowAsInitial()
                                                    ) { acc, model ->
                                                        acc.flatMapWithScope(scope) { scope, selectedOrNull ->
                                                            selectedOrNull.foldNullable(
                                                                ifNotNull = { selected ->
                                                                    selected.toMutableStateFlowAsInitial()
                                                                },
                                                                ifNull = {
                                                                    model
                                                                        .state
                                                                        .state
                                                                        .mapState(scope) { state ->
                                                                            state.fold(
                                                                                ifNotSelected = { null },
                                                                                ifSelected = { model.id }
                                                                            )
                                                                        }
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                    )
                                }
                            modelId.mapState(scope) { modelId ->
                                KeyValue(
                                    key = connection.provider,
                                    value = modelId,
                                )
                            }
                        }
                    )
                }

        val isSuccess: StateFlow<Boolean> =
            llmConnectionConfig.mapState(scope) { it != null }
    }

    @Pipe
    interface Dependencies {

        fun llmProvider(): LLMProviderModel.Dependencies

        fun llmConnectionMainConfig(): LLMConnectionMainModel.Dependencies
    }

    @SealUp(
        variants = [
            Variant(type = LLMProviderModel::class),
            Variant(type = LLMConnectionMainModel::class),
        ],
    )
    interface Element {

        val goBackHandler: GoBackHandler

        companion object
    }

    @SealUp(
        variants = [
            Variant(type = LLMProviderModel.Skeleton::class),
            Variant(type = LLMConnectionMainModel.Skeleton::class),
        ],
        serializable = true,
    )
    interface ElementSkeleton {

        companion object
    }

    @Serializable
    data class Skeleton(
        val stack: MutableStateFlow<NonEmptyStack<LLMConnectionModelElementSkeleton>> = NonEmptyStack(
            tail = ElementSkeleton.llmConnectionMainModelSkeleton(),
        ).toMutableStateFlowAsInitial(),
    )

    private val stackWithModels: StateFlow<NonEmptyStack<SkeletonWithModel<LLMConnectionModelElementSkeleton, LLMConnectionModelElement>>> =
        skeleton
            .stack
            .withModels(
                scope = scope,
                getKey = LLMConnectionModelElementSkeleton::ordinal,
            ) { modelScope, skeleton ->
                createModel(
                    modelScope = modelScope,
                    modelSkeleton = skeleton,
                )
            }

    private fun createModel(
        modelScope: CoroutineScope,
        modelSkeleton: LLMConnectionModelElementSkeleton,
    ): LLMConnectionModelElement = modelSkeleton.fold(
        ifLlmProviderModelSkeleton = { lLMConnectionTypeModelSkeleton ->
            Element.llmProviderModel(
                scope = modelScope,
                dependencies = dependencies.llmProvider(),
                skeleton = lLMConnectionTypeModelSkeleton,
            )
        },
        ifLlmConnectionMainModelSkeleton = { llmConnectionMainModelSkeleton ->
            Element.llmConnectionMainModel(
                scope = modelScope,
                dependencies = dependencies.llmConnectionMainConfig(),
                skeleton = llmConnectionMainModelSkeleton,
                openProviderConfig = {
                    skeleton.stack.push(
                        ElementSkeleton.llmProviderModelSkeleton()
                    )
                }
            )
        }
    )

    val stack: StateFlow<NonEmptyStack<LLMConnectionModelElement>> =
        stackWithModels.modelsOnly(scope)

    val goBackHandler: GoBackHandler = stackWithModels.goBackHandler(
        scope = scope,
        extractGoBackHandler = LLMConnectionModelElement::goBackHandler,
        updateSkeletonStack = skeleton.stack::value::set,
    )
}