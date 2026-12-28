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
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.loggable.annotations.Loggable
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.partition
import org.hnau.ouroboros.db.ToolId
import org.hnau.ouroboros.db.async.AsyncLaunchInfo
import org.hnau.ouroboros.db.async.deleteAsync
import org.hnau.ouroboros.db.async.insertAsyncLaunchInfos
import org.hnau.ouroboros.db.async.readAsyncLaunchInfos
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.impl.circle.tool.createTool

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

        val factory: Factory
    }

    private val launches: MutableStateFlow<List<AsyncLaunchInfo>> =
        dependencies.factory.initialLaunches.toMutableStateFlowAsInitial()

    internal val active: StateFlow<List<AsyncLaunchInfo>> = launches

    init {
        dependencies
            .factory
            .initialLaunches
            .forEach { launchInfo ->
                prepareLaunch(
                    launchInfo = launchInfo,
                ).fold(
                    ifLeft = { error ->
                        logger.e { "Failed to restore async task ${launchInfo.id.id}: $error" }
                    },
                    ifRight = { launch ->
                        scope.launch { launch() }
                    },
                )
            }
    }


    internal suspend fun launch(
        launchInfos: NonEmptyList<AsyncLaunchInfo>,
    ): Either<NonEmptyList<LaunchAndRemoveError>, Unit> = either {
        (val errors = first, val preparedLaunches = second) = launchInfos
            .map(::prepareLaunch)
            .partition()

        errors
            .toNonEmptyListOrNull()
            ?.let(::raise)

        dependencies.factory.addToDB(launchInfos)

        launches.update { current -> current + launchInfos }

        preparedLaunches.forEach { launch ->
            scope.launch { launch() }
        }
    }

    @Fold
    internal sealed interface LaunchAndRemoveError {

        data class ToolNotFound(
            val id: ToolId,
        ) : LaunchAndRemoveError

        data class UnableParseArgument(
            val id: ToolId,
            val error: Throwable,
        ) : LaunchAndRemoveError
    }

    private fun prepareLaunch(
        launchInfo: AsyncLaunchInfo,
    ): Either<LaunchAndRemoveError, suspend () -> Unit> = either {

        val asyncToolInfo = asyncToolInfos
            .firstOrNull { (val key) -> key == launchInfo.id }
            ?.value
            ?: raise(LaunchAndRemoveError.ToolNotFound(launchInfo.id))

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
            dependencies.factory.removeFromDB(launchInfo)
            launches.update { it - launchInfo }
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
            id = launchInfo.id,
        )
        val argument = asyncToolInfo
            .decodeArgument(launchInfo.serializedArgument)
            .mapLeft { error ->
                LaunchAndRemoveError.UnableParseArgument(
                    id = launchInfo.id,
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

    data class Factory(
        internal val initialLaunches: List<AsyncLaunchInfo>,
        internal val addToDB: suspend (NonEmptyList<AsyncLaunchInfo>) -> Unit,
        internal val removeFromDB: suspend (AsyncLaunchInfo) -> Unit,
    ) {

        @Pipe
        internal interface Dependencies {

            val dbAccessor: DBAccessor

            val userId: UserId
        }

        companion object {

            internal fun create(
                dependencies: Dependencies,
                initialAsyncs: List<AsyncLaunchInfo>,
            ): Factory = Factory(
                initialLaunches = initialAsyncs,
                addToDB = { asyncs ->
                    dependencies.dbAccessor.withConnection { connection ->
                        connection.insertAsyncLaunchInfos(
                            userId = dependencies.userId,
                            asyncLaunchInfos = asyncs,
                        )
                    }
                },
                removeFromDB = { asyncLaunchInfo ->
                    dependencies.dbAccessor.withConnection { connection ->
                        connection.deleteAsync(
                            userId = dependencies.userId,
                            asyncLaunchInfo = asyncLaunchInfo,
                        )
                    }
                },
            )

            internal suspend fun readInitialAsyncsAndCreate(
                dependencies: Dependencies,
            ): Factory {
                val initialAsyncs: List<AsyncLaunchInfo> = dependencies
                    .dbAccessor
                    .withConnection { connection ->
                        connection.readAsyncLaunchInfos(
                            userId = dependencies.userId,
                        )
                    }
                return create(
                    dependencies = dependencies,
                    initialAsyncs = initialAsyncs,
                )
            }

        }
    }
}
