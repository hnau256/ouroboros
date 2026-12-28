package org.hnau.ouroboros.ui.server.presenter

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.hnau.commons.gen.loggable.annotations.Loggable
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Loadable
import org.hnau.commons.kotlin.LoadableStateFlow
import org.hnau.commons.kotlin.coroutines.flow.state.combineState
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.ouroboros.dto.llm.LLMConnectionConfig
import org.hnau.ouroboros.dto.llm.LLMProviderConfig
import org.hnau.ouroboros.dto.llm.ModelId
import org.hnau.ouroboros.koog.getModels
import org.hnau.ouroboros.processor.api.UserProcessor
import org.hnau.ouroboros.processor.api.settings.UserSetting
import org.hnau.ouroboros.ui.common.LLMConnectionConfigState
import org.hnau.remotestate.common.toRemoteState

@Loggable
class LLMConnectionConfigPresenter internal constructor(
    scope: CoroutineScope,
    dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val userProcessor: UserProcessor
    }

    private val llmConnectionConfig: UserSetting<LLMConnectionConfig?> = dependencies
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
        llmConnectionConfig.update(
            LLMConnectionConfig(
                provider = provider,
                modelId = modelId,
            )
        )
        providerOverride.value = null
    }

    private fun createModelsOnce(
        scope: CoroutineScope,
        provider: LLMProviderConfig,
        retry: () -> Unit,
    ): StateFlow<Loadable<LLMConnectionConfigState.Connection.Models>> =
        LoadableStateFlow(
            scope = scope,
        ) {
            provider
                .getModels()
                .fold(
                    onFailure = { error ->
                        logger.w(
                            message = { "Unable receive models from LLM provider" },
                            throwable = error,
                        )
                        LLMConnectionConfigState.Connection.Models.Error(
                            message = error.stackTraceToString(),
                            retry = { retry() },
                        )
                    },
                    onSuccess = { models ->
                        models
                            .mapNotNull { model ->
                                ModelId.tryCreate(model.id)
                            }
                            .let(
                                LLMConnectionConfigState.Connection.Models::Success
                            )
                    }
                )
        }

    private fun createModels(
        scope: CoroutineScope,
        provider: LLMProviderConfig,
    ): StateFlow<Loadable<LLMConnectionConfigState.Connection.Models>> {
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
        models = createModels(
            scope = scope,
            provider = provider,
        ).toRemoteState(),
        selectedModel = llmConnectionConfig
            .value
            .mapState(scope) { config ->
                config
                    ?.takeIf { it.provider == provider }
                    ?.modelId
            }
            .toRemoteState(),
        setModel = { modelId ->
            setModel(
                provider = provider,
                modelId = modelId,
            )
        },
    )

    internal val state: LLMConnectionConfigState = LLMConnectionConfigState(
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
