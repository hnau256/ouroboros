package org.hnau.ouroboros.processor.impl.async

import arrow.core.Either
import arrow.core.raise.either
import org.hnau.commons.gen.fold.annotations.Fold
import org.hnau.commons.kotlin.KeyValue
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.api.async.AsyncLaunchInfo
import org.hnau.ouroboros.processor.api.tool.ToolId
import org.hnau.ouroboros.processor.impl.circle.tool.createTool

internal data class PreparedAsyncLaunch(
    val launchInfo: AsyncLaunchInfo,
    val argumentDescription: MarkDown,
    val execute: suspend () -> MarkDown,
)

internal class AsyncLaunchPreparer(
    private val asyncToolInfos: List<KeyValue<ToolId, AsyncToolInfo<*, *>>>,
) {

    fun prepare(
        launchInfo: AsyncLaunchInfo,
    ): Either<LaunchAndRemoveError, PreparedAsyncLaunch> = either {
        val asyncToolInfo = asyncToolInfos
            .firstOrNull { (val key) -> key == launchInfo.toolId }
            ?.value
            ?: raise(LaunchAndRemoveError.ToolNotFound(launchInfo.toolId))

        prepareAsyncTool(
            launchInfo = launchInfo,
            asyncToolInfo = asyncToolInfo,
        ).bind()
    }

    private fun <I, O> prepareAsyncTool(
        launchInfo: AsyncLaunchInfo,
        asyncToolInfo: AsyncToolInfo<I, O>,
    ): Either<LaunchAndRemoveError.UnableParseArgument, PreparedAsyncLaunch> = either {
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
        PreparedAsyncLaunch(
            launchInfo = launchInfo,
            argumentDescription = asyncToolInfo.argumentDescriber(argument),
            execute = {
                val result = tool.execute(argument)
                asyncToolInfo.responseDescriber(result)
            },
        )
    }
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