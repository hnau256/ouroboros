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
import org.hnau.ouroboros.dto.llm.LLMProviderConnectionConfig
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

    private val llmConfig: Setting<LLMConnectionConfig?> = dependencies
        .userProcessor
        .settings
        .llmConfig

    private val connectionOverride: MutableStateFlow<LLMProviderConnectionConfig?> =
        null.toMutableStateFlowAsInitial()

    private val connection: StateFlow<LLMProviderConnectionConfig?> = combineState(
        scope = scope,
        first = llmConfig.value.mapState(scope) { it?.connection },
        second = connectionOverride,
    ) { setting, override ->
        override ?: setting
    }

    private suspend fun setModel(
        connection: LLMProviderConnectionConfig,
        modelId: ModelId,
    ) {
        llmConfig.update {
            LLMConnectionConfig(
                connection = connection,
                modelId = modelId,
            ) to Unit
        }
        connectionOverride.value = null
    }

    private fun createModel(
        scope: CoroutineScope,
        connection: LLMProviderConnectionConfig,
        model: LLModel,
    ): LLMConnectionConfigState.Connection.Model {
        val id = model.id.let(::ModelId)
        return LLMConnectionConfigState.Connection.Model(
            id = id,
            state = llmConfig
                .value
                .mapState(scope) { config ->
                    config
                        ?.takeIf { it.connection == connection }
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
                                    connection = connection,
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
        connection: LLMProviderConnectionConfig,
        retry: () -> Unit,
    ): StateFlow<Loadable<LLMConnectionConfigState.Connection.LoadModelsResult>> =
        LoadableStateFlow(
            scope = scope,
        ) {
            connection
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
                                    connection = connection,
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
        connection: LLMProviderConnectionConfig,
    ): StateFlow<Loadable<LLMConnectionConfigState.Connection.LoadModelsResult>> {
        val modelsVersion = 0.toMutableStateFlowAsInitial()
        return modelsVersion.flatMapWithScope(scope) { scope, _ ->
            createModelsOnce(
                scope = scope,
                connection = connection,
                retry = { modelsVersion.update { it + 1 } },
            )
        }
    }

    private fun createConnection(
        scope: CoroutineScope,
        connection: LLMProviderConnectionConfig,
    ): LLMConnectionConfigState.Connection = LLMConnectionConfigState.Connection(
        config = connection,
        setModelManual = connection.supportsManualModel.ifTrue {
            { manualModel ->
                setModel(
                    connection = connection,
                    modelId = manualModel,
                )
            }
        },
        models = createModels(
            scope = scope,
            connection = connection,
        ).toRemoteState()
    )

    val state: LLMConnectionConfigState = LLMConnectionConfigState(
        connection = connection
            .mapWithScope(scope) { scope, connectionOrNull ->
                connectionOrNull?.let { connection ->
                    createConnection(
                        scope = scope,
                        connection = connection,
                    )
                }
            }
            .toRemoteState(),
        setConnection = { newConnection ->
            connectionOverride.value = newConnection
        },
    )
}