package org.hnau.bagent.ui.lib.server

import arrow.core.NonEmptyList
import io.ktor.server.application.log
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer

fun startApiServer(
    port: Int,
    handlers: NonEmptyList<ApiHandler<*>>,
): ApiServer = ApiServer(
    engine = embeddedServer(
        factory = CIO,
        port = port,
    ) {
        apiModule(
            processor = apiProcessor(
                handlers = handlers,
                onError = { error ->
                    log.error("Api request processing failed", error)
                },
            ),
        )
    }.start(),
)
