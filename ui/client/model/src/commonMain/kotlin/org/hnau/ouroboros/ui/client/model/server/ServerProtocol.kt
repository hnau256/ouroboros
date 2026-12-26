package org.hnau.ouroboros.ui.client.model.server

import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold

@Fold
@Serializable
enum class ServerProtocol {
    Ws, Wss;

    companion object
}

val ServerProtocol.scheme: String
    get() = fold(
        ifWs = { "ws" },
        ifWss = { "wss" },
    )
