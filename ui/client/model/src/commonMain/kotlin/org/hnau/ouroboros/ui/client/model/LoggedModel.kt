package org.hnau.ouroboros.ui.client.model

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.ouroboros.ui.client.model.settings.SettingsModel
import org.hnau.ouroboros.ui.common.LoggedState
import org.hnau.ouroboros.ui.common.SettingsState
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
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial

class LoggedModel(
    scope: CoroutineScope,
    private val skeleton: Skeleton,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val loggedState: LoggedState

        fun main(
            settingsOpener: SettingsModel.Opener,
        ): MainModel.Dependencies

        fun settings(
            settingsState: SettingsState,
        ): SettingsModel.Dependencies
    }

    @SealUp(
        variants = [
            Variant(
                type = MainModel::class,
                identifier = "main",
            ),
            Variant(
                type = SettingsModel::class,
                identifier = "settings",
            )
        ],
        sealedInterfaceName = "LoggedModelStackElementModel",
        wrappedValuePropertyName = "model",
    )
    interface ElementModel {

        val goBackHandler: GoBackHandler

        companion object
    }

    @SealUp(
        variants = [
            Variant(
                type = MainModel.Skeleton::class,
                identifier = "main",
            ),
            Variant(
                type = SettingsModel.Skeleton::class,
                identifier = "settings",
            ),
        ],
        sealedInterfaceName = "LoggedModelStackElementSkeleton",
        wrappedValuePropertyName = "skeleton",
        serializable = true,
    )
    interface ElementSkeleton {

        companion object
    }

    @Serializable
    data class Skeleton(
        val stack: MutableStateFlow<NonEmptyStack<LoggedModelStackElementSkeleton>> = NonEmptyStack(
            tail = ElementSkeleton.main(),
        ).toMutableStateFlowAsInitial(),
    )

    private val stackWithModels: StateFlow<NonEmptyStack<SkeletonWithModel<LoggedModelStackElementSkeleton, LoggedModelStackElementModel>>> =
        skeleton
            .stack
            .withModels(
                scope = scope,
                getKey = LoggedModelStackElementSkeleton::ordinal,
            ) { modelScope, skeleton ->
                createModel(
                    modelScope = modelScope,
                    skeleton = skeleton,
                )
            }

    private val settingsOpener
        get() = SettingsModel.Opener(
            openSettings = {
                skeleton.stack.push(
                    ElementSkeleton.settings(),
                )
            },
        )

    private fun createModel(
        modelScope: CoroutineScope,
        skeleton: LoggedModelStackElementSkeleton,
    ): LoggedModelStackElementModel = skeleton.fold(
        ifMain = { mainSkeleton ->
            ElementModel.main(
                scope = modelScope,
                skeleton = mainSkeleton,
                dependencies = dependencies.main(
                    settingsOpener = settingsOpener,
                ),
            )
        },
        ifSettings = { settingsSkeleton ->
            ElementModel.settings(
                scope = modelScope,
                skeleton = settingsSkeleton,
                dependencies = dependencies.settings(
                    settingsState = dependencies.loggedState.settings,
                ),
            )
        },
    )

    val stack: StateFlow<NonEmptyStack<LoggedModelStackElementModel>> =
        stackWithModels.modelsOnly(scope)

    val goBackHandler: GoBackHandler = stackWithModels.goBackHandler(
        scope = scope,
        extractGoBackHandler = LoggedModelStackElementModel::goBackHandler,
        updateSkeletonStack = skeleton.stack::value::set,
    )
}