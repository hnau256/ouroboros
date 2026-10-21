package org.hnau.bagent.ui.lib.server

import io.ktor.server.engine.EmbeddedServer

class ApiServer internal constructor(
    private val engine: EmbeddedServer<*, *>,
) {

    fun stop() {
        engine.stop(0, 0)
    }
}
