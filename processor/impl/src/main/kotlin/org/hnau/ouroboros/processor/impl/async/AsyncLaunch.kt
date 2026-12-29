package org.hnau.ouroboros.processor.impl.async

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import org.hnau.commons.gen.loggable.annotations.Loggable
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.runCatchingCancellable
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.ouroboros.processor.api.async.AsyncInfo
import org.hnau.ouroboros.processor.api.async.AsyncLaunchInfo
import org.hnau.ouroboros.processor.api.tool.ToolId

@Loggable
internal class AsyncLaunch(
    scope: CoroutineScope,
    launchInfo: AsyncLaunchInfo,
    asyncToolInfos: List<KeyValue<ToolId, AsyncToolInfo<*, *>>>,
    launchAction: suspend () -> Unit,
    onFinished: suspend () -> Unit,
) {

    private val job: Job = scope.launch(
        start = CoroutineStart.LAZY,
    ) {
        runCatchingCancellable {
            launchAction()
        }.onFailure { error ->
            logger.e {
                "Async task failed: $error"
            }
        }
        onFinished()
    }

    val info: AsyncInfo = AsyncInfo(
        toolId = launchInfo.toolId,
        description = launchInfo.description.markDown,
        arguments = launchInfo.describeArguments(
            asyncToolInfos = asyncToolInfos,
        ),
        cancel = {
            job.cancelAndJoin()
            onFinished()
        },
    )

    internal fun start() {
        job.start()
    }
}

private fun AsyncLaunchInfo.describeArguments(
    asyncToolInfos: List<KeyValue<ToolId, AsyncToolInfo<*, *>>>,
): MarkDown = asyncToolInfos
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