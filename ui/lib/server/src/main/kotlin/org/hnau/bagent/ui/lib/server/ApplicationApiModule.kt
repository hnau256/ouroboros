package org.hnau.bagent.ui.lib.server

import arrow.core.NonEmptyList
import io.ktor.http.ContentType
import io.ktor.server.application.Application
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondText
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import org.hnau.bagent.ui.lib.ApiRoute
import org.hnau.bagent.ui.lib.server.utils.apiProcessor

fun Application.apiModule(
    handlers: NonEmptyList<ApiHandler<*>>,
) {
    val processor = apiProcessor(
        handlers = handlers,
    )
    routing {
        post(ApiRoute) {
            val request = call.receiveText()
            val response = processor.process(request)
            call.respondText(
                text = response,
                contentType = ContentType.Application.Json,
            )
        }
    }
}
