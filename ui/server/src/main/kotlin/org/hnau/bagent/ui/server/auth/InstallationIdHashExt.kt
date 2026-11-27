package org.hnau.bagent.ui.server.auth

import org.hnau.bagent.db.InstallationIdHash
import org.hnau.bagent.ui.common.InstallationId
import java.security.MessageDigest

internal fun InstallationId.hash(): InstallationIdHash = MessageDigest
    .getInstance("SHA-256")
    .digest(uuid.toString().toByteArray())
    .toHexString()
    .let(InstallationIdHash.stringMapper.direct)
