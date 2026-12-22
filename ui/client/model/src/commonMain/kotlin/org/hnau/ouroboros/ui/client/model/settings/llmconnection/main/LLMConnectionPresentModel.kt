package org.hnau.ouroboros.ui.client.model.settings.llmconnection.main

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.app.model.goback.NeverGoBackHandler
import org.hnau.commons.app.model.messages.SharedMessagesHolder
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Loadable
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.CancelOrInProgress
import org.hnau.commons.kotlin.coroutines.actionOrInProgressIfExecuting
import org.hnau.commons.kotlin.coroutines.flow.state.flatMapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.map
import org.hnau.ouroboros.dto.llm.LLMProviderConfig
import org.hnau.ouroboros.dto.llm.ModelId
import org.hnau.ouroboros.ui.common.LLMConnectionConfigState
import org.hnau.ouroboros.ui.common.fold
import org.hnau.remotestate.client.invokeCatching
import org.hnau.remotestate.common.CallError

class LLMConnectionPresentModel(
    scope: CoroutineScope,
    private val dependencies: Dependencies,
    skeleton: Skeleton,
    val openProviderConfig: () -> Unit,
) {

    @Pipe
    interface Dependencies {

        val connection: LLMConnectionConfigState.Connection

        fun models(
            models: List<ModelId>,
        ): LLMConnectionModelsModel.Dependencies
    }

    @Serializable
    /*data*/ class Skeleton

    @Fold
    sealed interface Message {

        data class CallFailed(
            val error: CallError,
        ) : Message
    }

    private val messagesHolder: SharedMessagesHolder<Message> = SharedMessagesHolder()

    val messages: Flow<Message>
        get() = messagesHolder.messages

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
                                    .onLeft { error ->
                                        error
                                            .let(Message::CallFailed)
                                            .let(messagesHolder::sendMessage)
                                    }
                            }
                        )
                    },
                    ifModels = { models ->
                        Models.Success(
                            models.map { model ->
                                Models.Success.Model(
                                    id = model.id,
                                    selectIfNotSelected = model
                                        .state
                                        .state
                                        .flatMapWithScope(scope) { scope, state ->
                                            state.fold(
                                                ifSelected = { null.toMutableStateFlowAsInitial() },
                                                ifNotSelected = { select ->
                                                    actionOrInProgressIfExecuting(scope) {
                                                        select
                                                            .invokeCatching()
                                                            .onLeft { error ->
                                                                error
                                                                    .let(Message::CallFailed)
                                                                    .let(messagesHolder::sendMessage)
                                                            }
                                                    }
                                                },
                                            )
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