package org.hnau.ouroboros.processor.impl.async

import arrow.core.Either
import arrow.core.NonEmptyList
import arrow.core.raise.either
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.loggable.annotations.Loggable
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.partition
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.api.async.AsyncInfo
import org.hnau.ouroboros.processor.api.async.AsyncLaunchId
import org.hnau.ouroboros.processor.api.async.AsyncLaunchInfo
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.impl.circle.tool.createTool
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

    private val launches: MutableStateFlow<Map<AsyncLaunchId, AsyncLaunchInfo>> =
        dependencies.asyncsStorage.initialAsyncs.toMutableStateFlowAsInitial()

    private val jobsLock = Any()

    private var jobs: Map<AsyncLaunchId, Job> = emptyMap()

    internal val active: StateFlow<Map<AsyncLaunchId, AsyncInfo>> = launches.mapState(scope) { launchInfos ->
        launchInfos.mapValues { (val launchInfo = value) ->
            launchInfo.toAsyncInfo()
        }
    }

    private fun AsyncLaunchInfo.toAsyncInfo(): AsyncInfo {
        val arguments = asyncToolInfos
            .firstOrNull { (val key) -> key == toolId }
            ?.value
            ?.describeArgument(serializedArgument)
            ?.fold(
                ifLeft = { error ->
                    MarkDown("${serializedArgument} (arguments cannot be described: ${error.message})")
                },
                ifRight = { argumentDescription -> argumentDescription },
            )
            ?: MarkDown("${serializedArgument} (tool \"${toolId.id}\" is not available)")
        return AsyncInfo(
            toolId = toolId,
            description = description.markDown,
            arguments = arguments,
        )
    }

    init {
        dependencies
            .asyncsStorage
            .initialAsyncs
            .forEach { (val id = key, val launchInfo = value) ->
                prepareLaunch(
                    id = id,
                    launchInfo = launchInfo,
                ).fold(
                    ifLeft = { error ->
                        logger.e {
                            "Failed to restore async task ${id.id} " +
                                    "(tool: ${launchInfo.toolId.id}): $error"
                        }
                    },
                    ifRight = { launch ->
                        startLaunch(
                            id = id,
                            launchAction = launch,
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
                prepareLaunch(
                    id = id,
                    launchInfo = launchInfo,
                ).map { launch ->
                    KeyValue(
                        key = id,
                        value = launch,
                    )
                }
            }
            .partition()

        errors
            .toNonEmptyListOrNull()
            ?.let(::raise)

        dependencies.asyncsStorage.addToDB(launchInfos)

        launches.update { current -> current + launchInfos }

        preparedLaunches.forEach { (val id = key, val launchAction = value) ->
            startLaunch(
                id = id,
                launchAction = launchAction,
            )
        }
    }

    internal suspend fun cancel(
        ids: Set<AsyncLaunchId>,
    ) {
        val jobsToCancel = synchronized(jobsLock) {
            ids.mapNotNull { id -> jobs[id] }
        }
        jobsToCancel.forEach { job ->
            job.cancelAndJoin()
        }
        ids.forEach { id ->
            dependencies.asyncsStorage.removeFromDB(id)
            launches.update { current -> current - id }
        }
    }

    private fun startLaunch(
        id: AsyncLaunchId,
        launchAction: suspend () -> Unit,
    ) {
        val job = scope.launch(
            start = CoroutineStart.LAZY,
        ) {
            launchAction()
        }
        synchronized(jobsLock) {
            jobs = jobs + (id to job)
        }
        job.invokeOnCompletion {
            synchronized(jobsLock) {
                jobs = jobs - id
            }
        }
        job.start()
    }

    @Fold
    internal sealed interface LaunchAndRemoveError {

        data class ToolNotFound(
            val toolId: ToolId,
        ) : LaunchAndRemoveError

        data class UnableParseArgument(
            val toolId: ToolId,
            val error: Throwable,
        ) : LaunchAndRemoveError
    }

    private fun prepareLaunch(
        id: AsyncLaunchId,
        launchInfo: AsyncLaunchInfo,
    ): Either<LaunchAndRemoveError, suspend () -> Unit> = either {

        val asyncToolInfo = asyncToolInfos
            .firstOrNull { (val key) -> key == launchInfo.toolId }
            ?.value
            ?: raise(LaunchAndRemoveError.ToolNotFound(launchInfo.toolId))

        val preparedAsyncTool = prepareAsyncTool(
            launchInfo = launchInfo,
            asyncToolInfo = asyncToolInfo,
        ).bind()

        return@either {
            val responseDescription = preparedAsyncTool.execute()
            onAsyncToolCompleted(
                launchInfo,
                preparedAsyncTool.argumentDescription,
                responseDescription,
            )
            dependencies.asyncsStorage.removeFromDB(id)
            launches.update { it - id }
        }
    }

    private data class PreparedAsyncTool(
        val argumentDescription: MarkDown,
        val execute: suspend () -> MarkDown,
    )

    private fun <I, O> prepareAsyncTool(
        launchInfo: AsyncLaunchInfo,
        asyncToolInfo: AsyncToolInfo<I, O>,
    ): Either<LaunchAndRemoveError.UnableParseArgument, PreparedAsyncTool> = either {
        val tool = asyncToolInfo.tool.createTool(
            id = launchInfo.toolId,
        )
        val argument = asyncToolInfo
            .decodeArgument(launchInfo.serializedArgument)
            .mapLeft { error ->
                LaunchAndRemoveError.UnableParseArgument(
                    toolId = launchInfo.toolId,
                    error = error,
                )
            }
            .bind()
        PreparedAsyncTool(
            argumentDescription = asyncToolInfo.argumentDescriber(argument),
            execute = {
                val result = tool.execute(argument)
                asyncToolInfo.responseDescriber(result)
            },
        )
    }

}
