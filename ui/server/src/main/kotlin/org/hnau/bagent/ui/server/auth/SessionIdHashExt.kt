package org.hnau.bagent.ui.server.auth

import org.hnau.bagent.db.SessionTokenHash
import org.hnau.remotestate.SessionId
import java.security.MessageDigest

internal fun SessionId.hash(): SessionTokenHash = MessageDigest
    .getInstance("SHA-256")
    .digest(uuid.toString().toByteArray())
    .toHexString()
    .let(SessionTokenHash.stringMapper.direct)
