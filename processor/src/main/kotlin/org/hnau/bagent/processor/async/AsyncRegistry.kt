package org.hnau.bagent.processor.async

import arrow.core.Either
import arrow.core.NonEmptyList
import arrow.core.raise.either
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.hnau.bagent.db.Description
import org.hnau.bagent.db.ToolId
import org.hnau.bagent.db.async.AsyncLaunchInfo
import org.hnau.bagent.db.async.deleteAsync
import org.hnau.bagent.db.async.insertAsyncLaunchInfos
import org.hnau.bagent.db.async.readAsyncLaunchInfos
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.user.UserId
import org.hnau.bagent.processor.circle.tool.createTool
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.gen.loggable.annotations.Loggable
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial
import org.hnau.commons.kotlin.partition

@Loggable
class AsyncRegistry internal constructor(
    private val scope: CoroutineScope,
    private val dependencies: Dependencies,
    private val asyncToolInfos: List<KeyValue<ToolId, AsyncToolInfo<*, *>>>,
    private val onAsyncToolCompleted: suspend (
        id: ToolId,
        description: Description,
        resultDescription: MarkDown,
    ) -> Unit,
) {

    @Pipe
    interface Dependencies {

        val factory: Factory
    }

    private val launches: MutableStateFlow<List<AsyncLaunchInfo>> =
        dependencies.factory.initialLaunches.toMutableStateFlowAsInitial()

    val active: StateFlow<List<Description>> = launches.mapState(
        scope = scope,
    ) { asyncs ->
        asyncs.map(AsyncLaunchInfo::description)
    }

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


    suspend fun launch(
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
    sealed interface LaunchAndRemoveError {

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

        val executor = prepareAsyncTool(
            launchInfo = launchInfo,
            asyncToolInfo = asyncToolInfo,
        ).bind()

        return@either {
            val responseDescription = executor()
            onAsyncToolCompleted(
                launchInfo.id,
                launchInfo.description,
                responseDescription,
            )
            dependencies.factory.removeFromDB(launchInfo)
            launches.update { it - launchInfo }
        }
    }

    private fun <I, O> prepareAsyncTool(
        launchInfo: AsyncLaunchInfo,
        asyncToolInfo: AsyncToolInfo<I, O>,
    ): Either<LaunchAndRemoveError.UnableParseArgument, suspend () -> MarkDown> = either {
        val tool = asyncToolInfo.tool.createTool(
            id = launchInfo.id,
        )
        val argument = try {
            Json.decodeFromJsonElement(
                deserializer = asyncToolInfo.argumentSerializer,
                element = launchInfo.serializedArgument,
            )
        } catch (error: Throwable) {
            raise(
                LaunchAndRemoveError.UnableParseArgument(
                    id = launchInfo.id,
                    error = error,
                )
            )
        }
        {
            val result = tool.execute(argument)
            asyncToolInfo.responseDescriber(result)
        }
    }

    data class Factory(
        val initialLaunches: List<AsyncLaunchInfo>,
        val addToDB: suspend (NonEmptyList<AsyncLaunchInfo>) -> Unit,
        val removeFromDB: suspend (AsyncLaunchInfo) -> Unit,
    ) {

        @Pipe
        interface Dependencies {

            val dbAccessor: DBAccessor

            val userId: UserId
        }

        companion object {

            fun create(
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

            suspend fun readInitialAsyncsAndCreate(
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
