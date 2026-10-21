package org.hnau.bagent.ui.server

import org.hnau.bagent.ui.common.BAgentApiHandle

interface BAgentApiHandler {

    suspend fun getLastTaskMessage(
        request: BAgentApiHandle.GetLastTaskMessage,
    ): Int
}
