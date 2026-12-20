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
            Variant(type = SettingsMainModel::class),
            Variant(type = SettingsModelElementPage::class),
        ],
    )
    interface Element {

        @SealUp(
            variants = [
                Variant(type = LLMConnectionConfigModel::class),
            ],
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
            Variant(type = SettingsModelElementSkeletonPage::class),
        ],
        serializable = true,
    )
    interface ElementSkeleton {

        @SealUp(
            variants = [
                Variant(type = LLMConnectionConfigModel.Skeleton::class),
            ],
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
        val stack: MutableStateFlow<NonEmptyStack<SettingsModelElementSkeleton>> = NonEmptyStack(
            tail = ElementSkeleton.main,
        ).toMutableStateFlowAsInitial(),
    )

    private val stackWithModels: StateFlow<NonEmptyStack<SkeletonWithModel<SettingsModelElementSkeleton, SettingsModelElement>>> =
        skeleton
            .stack
            .withModels(
                scope = scope,
                getKey = SettingsModelElementSkeleton::ordinal,
            ) { modelScope, skeleton ->
                createModel(
                    modelScope = modelScope,
                    modelSkeleton = skeleton,
                )
            }

    private fun createModel(
        modelScope: CoroutineScope,
        modelSkeleton: SettingsModelElementSkeleton,
    ): SettingsModelElement = modelSkeleton.fold(
        ifMain = {
            Element.settingsMainModel(
                scope = modelScope,
                dependencies = dependencies.main(
                    settingsPageOpener = SettingsPageOpener(
                        openSettingsPage = { pageSkeleton ->
                            skeleton.stack.push(
                                ElementSkeleton.settingsModelElementSkeletonPage(
                                    pageSkeleton
                                )
                            )
                        }
                    )
                ),
            )
        },
        ifSettingsModelElementSkeletonPage = { pageSkeleton ->
            Element.settingsModelElementPage(
                pageSkeleton.fold(
                    ifLlmConnectionConfigModelSkeleton = { llmConnectionConfigSkeleton ->
                        Element.Page.llmConnectionConfigModel(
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

    val stack: StateFlow<NonEmptyStack<SettingsModelElement>> =
        stackWithModels.modelsOnly(scope)

    val goBackHandler: GoBackHandler = stackWithModels.goBackHandler(
        scope = scope,
        extractGoBackHandler = SettingsModelElement::goBackHandler,
        updateSkeletonStack = skeleton.stack::value::set,
    )
}