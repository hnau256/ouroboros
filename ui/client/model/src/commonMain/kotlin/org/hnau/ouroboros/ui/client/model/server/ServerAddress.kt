package org.hnau.ouroboros.ui.client.model.server

data class ServerAddress(
    val protocol: ServerProtocol,
    val host: ServerHost,
    val port: ServerPort,
) {

    val url: String
        get() = "${protocol.scheme}://${host.value}:${port.value}"

    companion object {

        fun parseOrNull(
            raw: String,
        ): ServerAddress? {
            val schemeSeparatorIndex = raw.indexOf("://")
            if (schemeSeparatorIndex <= 0) {
                return null
            }

            val scheme = raw.substring(0, schemeSeparatorIndex)
            val protocol = ServerProtocol
                .entries
                .firstOrNull { candidate ->
                    candidate.scheme.equals(scheme, ignoreCase = true)
                }
                ?: return null

            val remainder = raw.substring(schemeSeparatorIndex + 3)
            val portSeparatorIndex = remainder.lastIndexOf(':')
            if (portSeparatorIndex <= 0) {
                return null
            }

            val host = ServerHost
                .createOrError(remainder.substring(0, portSeparatorIndex))
                .getOrNull()
                ?: return null

            val port = ServerPort
                .createOrError(remainder.substring(portSeparatorIndex + 1))
                .getOrNull()
                ?: return null

            return ServerAddress(
                protocol = protocol,
                host = host,
                port = port,
            )
        }
    }
}
