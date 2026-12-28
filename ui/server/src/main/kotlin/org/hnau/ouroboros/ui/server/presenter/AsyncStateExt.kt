package org.hnau.ouroboros.ui.server.presenter

import org.hnau.ouroboros.processor.api.async.AsyncInfo
import org.hnau.ouroboros.ui.common.AsyncState

internal fun AsyncInfo.toAsyncState(): AsyncState = AsyncState(
    toolId = toolId,
    description = description,
    arguments = arguments,
)
