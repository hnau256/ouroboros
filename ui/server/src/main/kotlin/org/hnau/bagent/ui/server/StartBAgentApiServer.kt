package org.hnau.bagent.ui.server

import org.hnau.bagent.ui.common.BAgentApiHandle
import org.hnau.bagent.ui.common.dispatchRaw
import org.hnau.bagent.ui.lib.server.ApiServer
import org.hnau.bagent.ui.lib.server.startApiServer

fun startBAgentApiServer(
    port: Int,
    handler: BAgentApiHandler,
): ApiServer = startApiServer(
    port = port,
    handleSerializer = BAgentApiHandle.serializer,
    respond = { handle ->
        handle.dispatchRaw(
            ifGetLastTaskMessage = { request -> handler.getLastTaskMessage(request) },
        )
    },
)
