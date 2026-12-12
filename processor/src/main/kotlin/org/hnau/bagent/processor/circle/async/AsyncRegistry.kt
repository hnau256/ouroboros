package org.hnau.bagent.processor.circle.async

import arrow.core.Either
import arrow.core.raise.either
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.flow.state.mutable.toMutableStateFlowAsInitial

class AsyncRegistry internal constructor(
    private val scope: CoroutineScope,
    private val dependencies: Dependencies,
    private val onAsyncCompleted: suspend (AsyncDescription, AsyncResult) -> Unit,
) {

    @Pipe
    interface Dependencies {

        val factory: Factory
    }

    private val activeInfo: MutableStateFlow<List<AsyncInfo>> =
        dependencies.factory.initialAsyncs.toMutableStateFlowAsInitial()

    val active: StateFlow<List<AsyncDescription>> = activeInfo.mapState(
        scope = scope,
    ) { asyncs ->
        asyncs.map(AsyncInfo::description)
    }

    init {
        dependencies.factory.initialAsyncs.forEach { async ->
            launchAndRemote(
                async = async,
            )
        }
    }

    private fun launchAndRemote(
        async: AsyncInfo,
    ) {
        scope.launch {
            val result = async.type.execute()
            onAsyncCompleted(async.description, result)
            dependencies.factory.removeFromDB(async.description)
            activeInfo.update { it - async }
        }
    }

    suspend fun launch(
        async: AsyncInfo,
    ): Either<AsyncLaunchError, Unit> = either {
        dependencies.factory.addToDB(async).bind()
        activeInfo.update { it + async }
        launchAndRemote(async)
    }

    data class Factory(
        val initialAsyncs: List<AsyncInfo>,
        val addToDB: suspend (AsyncInfo) -> Either<AsyncLaunchError, Unit>,
        val removeFromDB: suspend (AsyncDescription) -> Unit,
    ) {

        @Pipe
        interface Dependencies {

            val dbAccessor: DBAccessor
        }

        companion object {

            fun create(
                dependencies: Dependencies,
                initialAsyncs: List<AsyncInfo>,
            ): Factory = Factory(
                initialAsyncs = initialAsyncs,
                addToDB = {
                    dependencies.dbAccessor.withConnection { connection ->
                        TODO("Add to DB")
                    }
                },
                removeFromDB = {
                    dependencies.dbAccessor.withConnection { connection ->
                        TODO("Remove from DB")
                    }
                },
            )

            suspend fun readInitialAsyncsAndCreate(
                dependencies: Dependencies,
            ): Factory {
                val initialAsyncs: List<AsyncInfo> = dependencies
                    .dbAccessor
                    .withConnection { connection ->
                        TODO("Read initial from DB")
                    }
                return create(
                    dependencies = dependencies,
                    initialAsyncs = initialAsyncs,
                )
            }

        }
    }
}