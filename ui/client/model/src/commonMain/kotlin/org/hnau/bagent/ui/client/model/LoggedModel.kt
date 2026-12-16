package org.hnau.bagent.ui.client.model

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.stack.NonEmptyStack
import org.hnau.commons.app.model.stack.SkeletonWithModel
import org.hnau.commons.app.model.stack.goBackHandler
import org.hnau.commons.app.model.stack.modelsOnly
import org.hnau.commons.app.model.stack.withModels
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial

class LoggedModel(
    scope: CoroutineScope,
    skeleton: Skeleton,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        fun main(): MainModel.Dependencies
    }

    @SealUp(
        variants = [
            Variant(
                type = MainModel::class,
                identifier = "main",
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
            )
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

    private fun createModel(
        modelScope: CoroutineScope,
        skeleton: LoggedModelStackElementSkeleton,
    ): LoggedModelStackElementModel = skeleton.fold(
        ifMain = { mainSkeleton ->
            ElementModel.main(
                scope = modelScope,
                skeleton = mainSkeleton,
                dependencies = dependencies.main(),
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