package org.hnau.ouroboros.ui.client.model.settings

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.ouroboros.ui.client.model.settings.llmconfig.LLMConnectionConfigModel
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.stack.NonEmptyStack
import org.hnau.commons.app.model.stack.SkeletonWithModel
import org.hnau.commons.app.model.stack.goBackHandler
import org.hnau.commons.app.model.stack.modelsOnly
import org.hnau.commons.app.model.stack.push
import org.hnau.commons.app.model.stack.tryDropLast
import org.hnau.commons.app.model.stack.withModels
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial

class SettingsModel(
    scope: CoroutineScope,
    private val skeleton: Skeleton,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        fun main(
            settingsPageOpener: SettingsPageOpener,
        ): SettingsMainModel.Dependencies

        fun llmConnectionConfig(): LLMConnectionConfigModel.Dependencies
    }

    @SealUp(
        variants = [
            Variant(
                type = SettingsMainModel::class,
                identifier = "main",
            ),
            Variant(
                type = SettingsPage::class,
                identifier = "page",
            ),
        ],
        sealedInterfaceName = "SettingsModelStackElementModel",
        wrappedValuePropertyName = "model",
    )
    interface ElementModel {

        @SealUp(
            variants = [
                Variant(
                    type = LLMConnectionConfigModel::class,
                    identifier = "llmConnectionConfig",
                ),
            ],
            sealedInterfaceName = "SettingsPage",
            wrappedValuePropertyName = "page",
        )
        interface Page {

            val goBackHandler: GoBackHandler

            companion object
        }

        val goBackHandler: GoBackHandler

        companion object
    }

    @SealUp(
        variants = [
            Variant(
                type = Unit::class,
                identifier = "main",
            ),
            Variant(
                type = SettingsPageSkeleton::class,
                identifier = "page",
            ),
        ],
        sealedInterfaceName = "SettingsModelStackElementSkeleton",
        wrappedValuePropertyName = "skeleton",
        serializable = true,
    )
    interface ElementSkeleton {

        @SealUp(
            variants = [
                Variant(
                    type = LLMConnectionConfigModel.Skeleton::class,
                    identifier = "llmConnectionConfig",
                ),
            ],
            sealedInterfaceName = "SettingsPageSkeleton",
            wrappedValuePropertyName = "page",
            serializable = true,
        )
        interface Page {

            companion object
        }

        companion object
    }

    data class Opener(
        val openSettings: () -> Unit,
    )

    @Serializable
    data class Skeleton(
        val stack: MutableStateFlow<NonEmptyStack<SettingsModelStackElementSkeleton>> = NonEmptyStack(
            tail = ElementSkeleton.main,
        ).toMutableStateFlowAsInitial(),
    )

    private val stackWithModels: StateFlow<NonEmptyStack<SkeletonWithModel<SettingsModelStackElementSkeleton, SettingsModelStackElementModel>>> =
        skeleton
            .stack
            .withModels(
                scope = scope,
                getKey = SettingsModelStackElementSkeleton::ordinal,
            ) { modelScope, skeleton ->
                createModel(
                    modelScope = modelScope,
                    modelSkeleton = skeleton,
                )
            }

    private fun createModel(
        modelScope: CoroutineScope,
        modelSkeleton: SettingsModelStackElementSkeleton,
    ): SettingsModelStackElementModel = modelSkeleton.fold(
        ifMain = {
            ElementModel.main(
                scope = modelScope,
                dependencies = dependencies.main(
                    settingsPageOpener = SettingsPageOpener(
                        openSettingsPage = { pageSkeleton ->
                            skeleton.stack.push(
                                ElementSkeleton.page(
                                    pageSkeleton
                                )
                            )
                        }
                    )
                ),
            )
        },
        ifPage = { pageSkeleton ->
            ElementModel.page(
                pageSkeleton.fold(
                    ifLlmConnectionConfig = { llmConnectionConfigSkeleton ->
                        ElementModel.Page.llmConnectionConfig(
                            scope = modelScope,
                            skeleton = llmConnectionConfigSkeleton,
                            dependencies = dependencies.llmConnectionConfig(),
                            goBack = { skeleton.stack.tryDropLast() },
                        )
                    }
                )
            )
        },
    )

    val stack: StateFlow<NonEmptyStack<SettingsModelStackElementModel>> =
        stackWithModels.modelsOnly(scope)

    val goBackHandler: GoBackHandler = stackWithModels.goBackHandler(
        scope = scope,
        extractGoBackHandler = SettingsModelStackElementModel::goBackHandler,
        updateSkeletonStack = skeleton.stack::value::set,
    )
}