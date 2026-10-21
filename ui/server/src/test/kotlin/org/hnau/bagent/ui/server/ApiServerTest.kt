package org.hnau.bagent.ui.server

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import kotlinx.coroutines.runBlocking
import org.hnau.bagent.dto.task.TaskId
import org.hnau.bagent.ui.common.BAgentApiHandle
import org.hnau.bagent.ui.lib.client.ApiClient
import java.net.ServerSocket
import kotlin.test.Test
import kotlin.test.assertEquals

class ApiServerTest {

    private val taskId = TaskId.new()
    private val failingTaskId = TaskId.new()

    private val handler = object : BAgentApiHandler {

        override suspend fun getLastTaskMessage(
            request: BAgentApiHandle.GetLastTaskMessage,
        ): Int {
            if (request.taskId == failingTaskId) {
                error("boom")
            }
            return 42
        }
    }

    @Test
    fun endToEnd() = runBlocking {
        val port = ServerSocket(0).use { it.localPort }
        val server = startBAgentApiServer(
            port = port,
            handler = handler,
        )
        val httpClient = HttpClient(CIO)
        val client = ApiClient(
            httpClient = httpClient,
            baseUrl = "http://127.0.0.1:$port",
            handleSerializer = BAgentApiHandle.serializer,
        )

        try {
            assertEquals(
                /* expected = */ 42,
                /* actual = */ client
                    .call(BAgentApiHandle.GetLastTaskMessage(taskId))
                    .getOrThrow(),
            )
            assertEquals(
                /* expected = */ "boom",
                /* actual = */ client
                    .call(BAgentApiHandle.GetLastTaskMessage(failingTaskId))
                    .exceptionOrNull()
                    ?.message,
            )
        } finally {
            httpClient.close()
            server.stop()
        }
    }
}
