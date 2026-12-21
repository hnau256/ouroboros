package org.hnau.ouroboros.ui.server.presenter

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.LoadableStateFlow
import org.hnau.commons.kotlin.coroutines.flow.state.combineState
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.foldBoolean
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

    private val llmConfig = dependencies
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

    val state: LLMConnectionConfigState = LLMConnectionConfigState(
        connection = connection.mapWithScope(scope) { scope, connectionOrNull ->
            connectionOrNull?.let { connection ->
                LLMConnectionConfigState.Connection(
                    config = connection,
                    models = LoadableStateFlow(scope) {
                        connection
                            .toConnection()
                            .getModels()
                            .getOrNull()
                            ?.let { models ->
                                models.map { model ->
                                    val id = model.id.let(::ModelId)
                                    LLMConnectionConfigState.Connection.Model(
                                        id = id,
                                        state = llmConfig
                                            .value
                                            .mapState(scope) { config ->
                                                config?.modelId == id
                                            }
                                            .mapState(scope) { isSelected ->
                                                isSelected.foldBoolean(
                                                    ifTrue = {
                                                        LLMConnectionConfigState.Connection.Model.State.Selected
                                                    },
                                                    ifFalse = {
                                                        LLMConnectionConfigState.Connection.Model.State.NotSelected(
                                                            {
                                                                llmConfig.update {
                                                                    LLMConnectionConfig(
                                                                        connection = connection,
                                                                        modelId = id,
                                                                    ) to Unit
                                                                }
                                                            }
                                                        )
                                                    }
                                                )
                                            }
                                            .toRemoteState()
                                    )
                                }
                            }
                    }.toRemoteState()
                )
            }
        }.toRemoteState(),
        setConnection = { newConnection ->
            connectionOverride.value = newConnection
        },
    )
}