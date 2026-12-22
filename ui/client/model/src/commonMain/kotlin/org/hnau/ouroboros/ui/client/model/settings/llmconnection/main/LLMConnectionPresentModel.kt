package org.hnau.ouroboros.ui.client.model.settings.llmconnection.main

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Loadable
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrInProgressIfExecuting
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.foldNullable
import org.hnau.commons.kotlin.map
import org.hnau.ouroboros.dto.llm.LLMProviderConfig
import org.hnau.ouroboros.dto.llm.ModelId
import org.hnau.ouroboros.ui.client.model.NetworkErrorShower
import org.hnau.ouroboros.ui.common.LLMConnectionConfigState
import org.hnau.ouroboros.ui.common.fold
import org.hnau.remotestate.client.invokeCatching

class LLMConnectionPresentModel(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
    skeleton: Skeleton,
    val openProviderConfig: () -> Unit,
) {

    @Pipe
    interface Dependencies {

        val connection: LLMConnectionConfigState.Connection

        val networkErrorShower: NetworkErrorShower

        fun models(
            models: List<ModelId>,
        ): LLMConnectionModelsModel.Dependencies
    }

    @Serializable
    /*data*/ class Skeleton

    @Fold
    sealed interface Models {

        data class Error(
            val error: String?,
            val retry: StateFlow<ActionOrElse<Unit, CancelOrInProgress.InProgress>>,
        ) : Models

        data class Success(
            val models: List<Model>,
        ) : Models {

            data class Model(
                val id: ModelId,
                val selectIfNotSelected: StateFlow<ActionOrElse<Unit, CancelOrInProgress.InProgress>?>,
            )
        }
    }

    val provider: LLMProviderConfig
        get() = dependencies.connection.provider

    val models: StateFlow<Loadable<Models>> = dependencies
        .connection
        .models
        .state
        .mapWithScope(scope) { scope, modelsOrLoading ->
            modelsOrLoading.map { modelsOrError ->
                modelsOrError.fold(
                    ifError = { error, retry ->
                        Models.Error(
                            error = error,
                            retry = actionOrInProgressIfExecuting(scope) {
                                retry
                                    .invokeCatching()
                                    .onLeft(dependencies.networkErrorShower::show)
                            }
                        )
                    },
                    ifSuccess = { models ->
                        Models.Success(
                            models.map { model ->
                                Models.Success.Model(
                                    id = model,
                                    selectIfNotSelected = dependencies
                                        .connection
                                        .selectedModel
                                        .state
                                        .flatMapWithScope(scope) { scope, selectedModelOrNull ->
                                            if (selectedModelOrNull == model) {
                                                return@flatMapWithScope null.toMutableStateFlowAsInitial()
                                            }
                                            actionOrInProgressIfExecuting(scope) {
                                                dependencies
                                                    .connection
                                                    .setModel
                                                    .invokeCatching(model)
                                                    .onLeft(dependencies.networkErrorShower::show)
                                            }
                                        }
                                )
                            }
                        )
                    }
                )
            }
        }


    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}