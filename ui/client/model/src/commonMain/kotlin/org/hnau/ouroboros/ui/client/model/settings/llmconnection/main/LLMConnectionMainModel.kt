package org.hnau.ouroboros.ui.client.model.settings.llmconnection.main

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.hnau.commons.app.model.goback.GoBackHandler
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.gen.sealup.annotations.SealUp
import org.hnau.commons.gen.sealup.annotations.Variant
import org.hnau.commons.kotlin.coroutines.flow.state.derivedStateFlowOf
import org.hnau.commons.kotlin.coroutines.flow.state.mapWithScope
import org.hnau.commons.kotlin.foldNullable
import org.hnau.commons.kotlin.getOrInit
import org.hnau.commons.kotlin.shrinkType
import org.hnau.commons.kotlin.toAccessor
import org.hnau.ouroboros.ui.common.LLMConnectionConfigState
import org.hnau.ouroboros.ui.common.SettingsState

class LLMConnectionMainModel(
    scope: CoroutineScope,
    skeleton: Skeleton,
    dependencies: Dependencies,
    openProviderConfig: () -> Unit,
) {

    @SealUp(
        variants = [
            Variant(LLMConnectionEmptyModel::class),
            Variant(LLMConnectionPresentModel::class),
        ],
    )
    interface State {

        val goBackHandler: GoBackHandler

        companion object
    }

    @SealUp(
        variants = [
            Variant(Unit::class, identifier = "llmConnectionEmptyModelSkeleton"),
            Variant(LLMConnectionPresentModel.Skeleton::class),
        ],
        serializable = true,
    )
    interface StateSkeleton {

        companion object
    }

    @Pipe
    interface Dependencies {

        val settingsState: SettingsState

        fun present(
            connection: LLMConnectionConfigState.Connection
        ): LLMConnectionPresentModel.Dependencies
    }

    @Serializable
    data class Skeleton(
        var state: LLMConnectionMainModelStateSkeleton? = null,
    )

    val state: StateFlow<LLMConnectionMainModelState> = dependencies
        .settingsState
        .llmConnectionConfig
        .connection
        .state
        .mapWithScope(scope) { scope, connectionOrNull ->
            connectionOrNull.foldNullable(
                ifNull = {
                    State.llmConnectionEmptyModel(
                        openProviderConfig = openProviderConfig,
                    )
                },
                ifNotNull = { connection ->
                    State.llmConnectionPresentModel(
                        scope = scope,
                        openProviderConfig = openProviderConfig,
                        dependencies = dependencies.present(
                            connection = connection,
                        ),
                        skeleton = skeleton::state
                            .toAccessor()
                            .shrinkType<_, LLMConnectionMainModelStateSkeleton.LlmConnectionPresentModelSkeleton>()
                            .getOrInit { StateSkeleton.llmConnectionPresentModelSkeleton() }
                            .stateSkeleton,
                    )
                }
            )
        }

    val goBackHandler: GoBackHandler = derivedStateFlowOf(scope) {
        state.state.goBackHandler.state
    }
}