package org.hnau.bagent.ui.server

import org.hnau.bagent.ui.common.BAgentApiHandle
import org.hnau.bagent.ui.lib.server.respond

suspend fun BAgentApiHandle<*>.respond(
    handler: BAgentApiHandler,
): String = when (this) {
    is BAgentApiHandle.GetLastTaskMessage -> respond { handler.getLastTaskMessage(this) }
}
