package org.hnau.bagent.ui.lib.server

import io.ktor.http.ContentType
import io.ktor.server.application.Application
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondText
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import org.hnau.bagent.ui.lib.ApiRoute

internal fun Application.apiModule(
    processor: ApiProcessor,
) {
    routing {
        post(ApiRoute) {
            call.respondText(
                text = processor.process(call.receiveText()),
                contentType = ContentType.Application.Json,
            )
        }
    }
}
