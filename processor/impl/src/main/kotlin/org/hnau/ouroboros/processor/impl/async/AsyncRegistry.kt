package org.hnau.ouroboros.processor.impl.async

import arrow.core.Either
import arrow.core.NonEmptyList
import arrow.core.raise.either
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.hnau.commons.gen.loggable.annotations.Loggable
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.partition
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.api.async.AsyncInfo
import org.hnau.ouroboros.processor.api.async.AsyncLaunchId
import org.hnau.ouroboros.processor.api.async.AsyncLaunchInfo
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.impl.storage.UserAsyncsStorage

@Loggable
internal class AsyncRegistry internal constructor(
    private val scope: CoroutineScope,
    private val dependencies: Dependencies,
    private val asyncToolInfos: List<KeyValue<ToolId, AsyncToolInfo<*, *>>>,
    private val onAsyncToolCompleted: suspend (
        launchInfo: AsyncLaunchInfo,
        argumentDescription: MarkDown,
        resultDescription: MarkDown,
    ) -> Unit,
) {

    @Pipe
    internal interface Dependencies {

        val asyncsStorage: UserAsyncsStorage
    }

    private val launchPreparer = AsyncLaunchPreparer(
        asyncToolInfos = asyncToolInfos,
    )

    private val state: MutableStateFlow<Map<AsyncLaunchId, AsyncLaunch>> =
        emptyMap<AsyncLaunchId, AsyncLaunch>().toMutableStateFlowAsInitial()

    internal val active: StateFlow<Map<AsyncLaunchId, AsyncInfo>> = state.mapState(scope) { launches ->
        launches.mapValues { (val launch = value) ->
            launch.info
        }
    }

    init {
        dependencies
            .asyncsStorage
            .initialAsyncs
            .forEach { (val id = key, val launchInfo = value) ->
                launchPreparer
                    .prepare(
                        launchInfo = launchInfo,
                    )
                    .fold(
                        ifLeft = { error ->
                            logger.e {
                                "Failed to restore async task ${id.id} " +
                                        "(tool: ${launchInfo.toolId.id}): $error"
                            }
                            scope.launch {
                                removeLaunches(
                                    ids = setOf(id),
                                )
                            }
                        },
                        ifRight = { preparedLaunch ->
                            startLaunch(
                                id = id,
                                launchInfo = launchInfo,
                                launchAction = preparedLaunch.toLaunchAction(
                                    launchInfo = launchInfo,
                                ),
                            )
                        },
                    )
            }
    }

    internal suspend fun launch(
        launchInfos: Map<AsyncLaunchId, AsyncLaunchInfo>,
    ): Either<NonEmptyList<LaunchAndRemoveError>, Unit> = either {
        if (launchInfos.isEmpty()) {
            return@either
        }

        (val errors = first, val preparedLaunches = second) = launchInfos
            .map { (val id = key, val launchInfo = value) ->
                launchPreparer
                    .prepare(
                        launchInfo = launchInfo,
                    )
                    .map { preparedLaunch ->
                        KeyValue(
                            key = id,
                            value = preparedLaunch,
                        )
                    }
            }
            .partition()

        errors
            .toNonEmptyListOrNull()
            ?.let(::raise)

        dependencies.asyncsStorage.addToDB(launchInfos)

        preparedLaunches.forEach { (val id = key, val preparedLaunch = value) ->
            val launchInfo = launchInfos.getValue(id)
            startLaunch(
                id = id,
                launchInfo = launchInfo,
                launchAction = preparedLaunch.toLaunchAction(
                    launchInfo = launchInfo,
                ),
            )
        }
    }

    private fun PreparedAsyncLaunch.toLaunchAction(
        launchInfo: AsyncLaunchInfo,
    ): suspend () -> Unit = {
        val responseDescription = execute()
        onAsyncToolCompleted(
            launchInfo,
            argumentDescription,
            responseDescription,
        )
    }

    private fun startLaunch(
        id: AsyncLaunchId,
        launchInfo: AsyncLaunchInfo,
        launchAction: suspend () -> Unit,
    ) {
        val launch = AsyncLaunch(
            scope = scope,
            launchInfo = launchInfo,
            asyncToolInfos = asyncToolInfos,
            launchAction = launchAction,
            onFinished = {
                removeLaunches(
                    ids = setOf(id),
                )
            },
        )
        state.update { current -> current + (id to launch) }
        launch.start()
    }

    private suspend fun removeLaunches(
        ids: Set<AsyncLaunchId>,
    ) {
        ids.forEach { id ->
            dependencies.asyncsStorage.removeFromDB(id)
        }
        state.update { current -> current - ids }
    }
}