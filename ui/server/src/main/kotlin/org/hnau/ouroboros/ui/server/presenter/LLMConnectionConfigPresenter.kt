package org.hnau.ouroboros.ui.server.presenter

import ai.koog.prompt.llm.LLModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Loadable
import org.hnau.commons.kotlin.LoadableStateFlow
import org.hnau.commons.kotlin.coroutines.flow.state.combineState
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.ifTrue
import org.hnau.ouroboros.db.settings.Setting
import org.hnau.ouroboros.dto.llm.LLMConnectionConfig
import org.hnau.ouroboros.dto.llm.LLMProviderConfig
import org.hnau.ouroboros.dto.llm.ModelId
import org.hnau.ouroboros.koog.toConnection
import org.hnau.ouroboros.processor.UserProcessor
import org.hnau.ouroboros.ui.common.LLMConnectionConfigState
import org.hnau.remotestate.common.toRemoteState

class LLMConnectionConfigPresenter(
    scope: CoroutineScope,
    dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val userProcessor: UserProcessor
    }

    private val llmConnectionConfig: Setting<LLMConnectionConfig?> = dependencies
        .userProcessor
        .settings
        .llmConnectionConfig

    private val providerOverride: MutableStateFlow<LLMProviderConfig?> =
        null.toMutableStateFlowAsInitial()

    private val provider: StateFlow<LLMProviderConfig?> = combineState(
        scope = scope,
        first = llmConnectionConfig.value.mapState(scope) { it?.provider },
        second = providerOverride,
    ) { setting, override ->
        override ?: setting
    }

    private suspend fun setModel(
        provider: LLMProviderConfig,
        modelId: ModelId,
    ) {
        llmConnectionConfig.update {
            LLMConnectionConfig(
                provider = provider,
                modelId = modelId,
            ) to Unit
        }
        providerOverride.value = null
    }

    private fun createModel(
        scope: CoroutineScope,
        provider: LLMProviderConfig,
        model: LLModel,
    ): LLMConnectionConfigState.Connection.Model {
        val id = model.id.let(::ModelId)
        return LLMConnectionConfigState.Connection.Model(
            id = id,
            state = llmConnectionConfig
                .value
                .mapState(scope) { config ->
                    config
                        ?.takeIf { it.provider == provider }
                        ?.modelId == id
                }
                .mapState(scope) { isSelected ->
                    isSelected.foldBoolean(
                        ifTrue = {
                            LLMConnectionConfigState.Connection.Model.State.Selected
                        },
                        ifFalse = {
                            LLMConnectionConfigState.Connection.Model.State.NotSelected {
                                setModel(
                                    provider = provider,
                                    modelId = id,
                                )
                            }
                        }
                    )
                }
                .toRemoteState()
        )
    }

    private fun createModelsOnce(
        scope: CoroutineScope,
        provider: LLMProviderConfig,
        retry: () -> Unit,
    ): StateFlow<Loadable<LLMConnectionConfigState.Connection.LoadModelsResult>> =
        LoadableStateFlow(
            scope = scope,
        ) {
            provider
                .toConnection()
                .getModels()
                .fold(
                    onFailure = { error ->
                        LLMConnectionConfigState.Connection.LoadModelsResult.Error(
                            message = error.message,
                            retry = { retry() },
                        )
                    },
                    onSuccess = { models ->
                        models
                            .map { model ->
                                createModel(
                                    scope = scope,
                                    model = model,
                                    provider = provider,
                                )
                            }
                            .let(
                                LLMConnectionConfigState.Connection.LoadModelsResult::Models
                            )
                    }
                )
        }

    private fun createModels(
        scope: CoroutineScope,
        provider: LLMProviderConfig,
    ): StateFlow<Loadable<LLMConnectionConfigState.Connection.LoadModelsResult>> {
        val modelsVersion = 0.toMutableStateFlowAsInitial()
        return modelsVersion.flatMapWithScope(scope) { scope, _ ->
            createModelsOnce(
                scope = scope,
                provider = provider,
                retry = { modelsVersion.update { it + 1 } },
            )
        }
    }

    private fun createConnection(
        scope: CoroutineScope,
        provider: LLMProviderConfig,
    ): LLMConnectionConfigState.Connection = LLMConnectionConfigState.Connection(
        provider = provider,
        setModelManual = provider.supportsManualModel.ifTrue {
            { manualModel ->
                setModel(
                    provider = provider,
                    modelId = manualModel,
                )
            }
        },
        models = createModels(
            scope = scope,
            provider = provider,
        ).toRemoteState()
    )

    val state: LLMConnectionConfigState = LLMConnectionConfigState(
        connection = provider
            .mapWithScope(scope) { scope, providerOrNull ->
                providerOrNull?.let { provider ->
                    createConnection(
                        scope = scope,
                        provider = provider,
                    )
                }
            }
            .toRemoteState(),
        setProvider = { newProvider ->
            providerOverride.value = newProvider
        },
    )
}
