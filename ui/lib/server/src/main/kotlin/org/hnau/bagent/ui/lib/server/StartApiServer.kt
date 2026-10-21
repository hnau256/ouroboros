package org.hnau.bagent.ui.lib.server

import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import kotlinx.serialization.KSerializer
import org.hnau.bagent.ui.lib.ApiHandle

fun <H : ApiHandle<*>> startApiServer(
    port: Int,
    handleSerializer: KSerializer<H>,
    respond: suspend (H) -> String,
): ApiServer = ApiServer(
    engine = embeddedServer(
        factory = CIO,
        port = port,
    ) {
        apiModule(
            processor = apiProcessor(
                handleSerializer = handleSerializer,
                respond = respond,
            )
        )
    }.start(),
)
