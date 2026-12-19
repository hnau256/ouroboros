package org.hnau.ouroboros.ui.client.model.settings.llmconfig

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import org.hnau.ouroboros.dto.llm.LLMConnectionConfig
import org.hnau.ouroboros.dto.llm.foldRaw
import org.hnau.ouroboros.ui.client.model.settings.llmconfig.type.DeepseekConfigModel
import org.hnau.ouroboros.ui.client.model.settings.llmconfig.type.OllamaConfigModel
import org.hnau.ouroboros.ui.common.SettingsState
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.app.model.messages.SharedMessagesHolder
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrInProgressIfExecuting
import org.hnau.commons.kotlin.coroutines.flow.state.derivedStateFlowOf
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.foldNullable
import org.hnau.remotestate.client.invokeCatching
import org.hnau.remotestate.common.CallError

class LLMConnectionConfigModel(
    scope: CoroutineScope,
    dependencies: Dependencies,
    private val skeleton: Skeleton,
    goBack: () -> Unit,
) {

    data class Tab(
        val scope: CoroutineScope,
        private val dependencies: Dependencies,
    ) {

        @Pipe
        interface Dependencies {

            val settingsState: SettingsState

            fun page(): LLMConnectionConfigModel.Dependencies
        }

        fun createPageSkeleton(): Skeleton = dependencies
            .settingsState
            .llmConnectionConfig
            .current
            .state
            .value
            .foldNullable(
                ifNull = Skeleton::createForNew,
                ifNotNull = Skeleton::createForEdit,
            )

        val llmConnectionConfig: StateFlow<LLMConnectionConfig?>
            get() = dependencies.settingsState.llmConnectionConfig.current.state

        val isSuccess: StateFlow<Boolean> =
            llmConnectionConfig.mapState(scope) { it != null }
    }

    @Pipe
    interface Dependencies {

        val settingsState: SettingsState
    }

    @SealUp(
        variants = [
            Variant(
                type = DeepseekConfigModel::class,
                identifier = "deepseek",
            ),
            Variant(
                type = OllamaConfigModel::class,
                identifier = "ollama",
            ),
        ],
        wrappedValuePropertyName = "type",
        sealedInterfaceName = "LLMConnectionConfigModelType",
    )
    interface Type {

        val configOrNull: StateFlow<LLMConnectionConfig?>

        companion object
    }

    @SealUp(
        variants = [
            Variant(
                type = DeepseekConfigModel.Skeleton::class,
                identifier = "deepseek",
            ),
            Variant(
                type = OllamaConfigModel.Skeleton::class,
                identifier = "ollama",
            ),
        ],
        wrappedValuePropertyName = "type",
        sealedInterfaceName = "LLMConnectionConfigModelTypeSkeleton",
    )
    interface TypeSkeleton {

        companion object
    }

    @Serializable
    data class Skeleton(
        val type: MutableStateFlow<LLMConnectionConfigModelTypeSkeleton>,
    ) {

        companion object {

            private fun create(
                type: LLMConnectionConfigModelTypeSkeleton,
            ): Skeleton = Skeleton(
                type = type.toMutableStateFlowAsInitial(),
            )

            fun createForNew(): Skeleton = create(
                type = TypeSkeleton.ollama(
                    OllamaConfigModel.Skeleton.createForNew(),
                )
            )

            fun createForEdit(
                config: LLMConnectionConfig,
            ): Skeleton = create(
                type = config.foldRaw(
                    ifDeepSeek = { deepseekConfig ->
                        TypeSkeleton.deepseek(
                            DeepseekConfigModel.Skeleton.createForEdit(deepseekConfig)
                        )
                    },
                    ifOllama = { ollamaConfig ->
                        TypeSkeleton.ollama(
                            OllamaConfigModel.Skeleton.createForEdit(ollamaConfig)
                        )
                    }
                )
            )
        }
    }

    val type: StateFlow<LLMConnectionConfigModelType> = skeleton
        .type
        .mapWithScope(scope) { scope, type ->
            type.fold(
                ifDeepseek = { deepseekSkeleton ->
                    Type.deepseek(
                        scope = scope,
                        skeleton = deepseekSkeleton,
                    )
                },
                ifOllama = { ollamaSkeleton ->
                    Type.ollama(
                        scope = scope,
                        skeleton = ollamaSkeleton,
                    )
                }
            )
        }

    fun setType(
        newType: LLMConnectionConfigType,
    ) {
        skeleton.type.update { current ->
            val currentType = current.fold(
                ifDeepseek = { LLMConnectionConfigType.Deepseek },
                ifOllama = { LLMConnectionConfigType.Ollama },
            )
            if (newType == currentType) {
                return@update current
            }
            newType.fold(
                ifDeepseek = {
                    TypeSkeleton.deepseek(
                        deepseek = DeepseekConfigModel.Skeleton.createForNew(),
                    )
                },
                ifOllama = {
                    TypeSkeleton.ollama(
                        ollama = OllamaConfigModel.Skeleton.createForNew(),
                    )
                }
            )
        }
    }

    val saveAndExitOrInProgressOrDisabled: StateFlow<ActionOrElse<Unit, CancelOrInProgress.InProgress>?> =
        derivedStateFlowOf(scope) { type.state.configOrNull.state }.flatMapWithScope(
            scope = scope,
        ) { scope, configOrNull ->
            configOrNull.foldNullable(
                ifNull = { null.toMutableStateFlowAsInitial() },
                ifNotNull = { config ->
                    actionOrInProgressIfExecuting(
                        scope = scope,
                    ) {
                        dependencies
                            .settingsState
                            .llmConnectionConfig
                            .update
                            .invokeCatching(config)
                            .fold(
                                ifLeft = { error ->
                                    error
                                        .let(Message::CallFailed)
                                        .let(messagesHolder::sendMessage)

                                },
                                ifRight = { goBack() }
                            )
                    }
                }
            )
        }

    @Fold
    sealed interface Message {

        data class CallFailed(
            val error: CallError,
        ) : Message
    }

    private val messagesHolder: SharedMessagesHolder<Message> = SharedMessagesHolder()

    val messages: Flow<Message>
        get() = messagesHolder.messages

    val goBackHandler: GoBackHandler
        get() = NeverGoBackHandler
}