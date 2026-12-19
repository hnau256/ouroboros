package org.hnau.ouroboros.ui.server.auth

import org.hnau.ouroboros.db.InstallationIdHash
import org.hnau.ouroboros.ui.common.InstallationId
import java.security.MessageDigest

internal fun InstallationId.hash(): InstallationIdHash = MessageDigest
    .getInstance("SHA-256")
    .digest(uuid.toString().toByteArray())
    .toHexString()
    .let(InstallationIdHash.stringMapper.direct)
