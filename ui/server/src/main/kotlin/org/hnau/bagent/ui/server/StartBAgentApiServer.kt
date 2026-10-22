package org.hnau.bagent.ui.server

import arrow.core.nonEmptyListOf
import kotlinx.serialization.KSerializer
import org.hnau.bagent.ui.common.BAgentApiHandle
import org.hnau.bagent.ui.lib.server.ApiServer
import org.hnau.bagent.ui.lib.server.apiHandler
import org.hnau.bagent.ui.lib.server.startApiServer

private val contractSerializer: KSerializer<BAgentApiHandle<*>> =
    BAgentApiHandle.serializer

fun startBAgentApiServer(
    port: Int,
    handler: BAgentApiHandler,
): ApiServer {
    checkNotNull(contractSerializer)
    return startApiServer(
        port = port,
        handlers = nonEmptyListOf(
            apiHandler { handle: BAgentApiHandle.GetLastTaskMessage ->
                handler.getLastTaskMessage(handle)
            },
        ),
    )
}
