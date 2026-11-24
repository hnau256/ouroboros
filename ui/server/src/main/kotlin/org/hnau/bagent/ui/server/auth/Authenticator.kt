package org.hnau.bagent.ui.server.auth

import at.favre.lib.crypto.bcrypt.BCrypt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.hnau.bagent.db.PasswordCredentialsStorage
import org.hnau.bagent.dto.user.UserId
import org.hnau.bagent.ui.common.auth.Credentials
import org.hnau.bagent.ui.common.auth.Password
import org.hnau.commons.gen.pipe.annotations.Pipe
import kotlin.uuid.Uuid

class Authenticator(
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val passwordCredentialsStorage: PasswordCredentialsStorage
    }

    suspend fun authenticate(
        credentials: Credentials,
    ): UserId? {
        val stored = dependencies
            .passwordCredentialsStorage
            .find(
                login = credentials.login.login,
            )
        val verified = verifyPassword(
            password = credentials.password,
            passwordHash = stored?.passwordHash ?: dummyPasswordHash,
        )
        return stored
            ?.userId
            ?.takeIf { verified }
    }

    companion object {

        private const val BCryptCost = 12

        private val dummyPasswordHash: String by lazy {
            BCrypt
                .withDefaults()
                .hashToString(BCryptCost, Uuid.random().toString().toCharArray())
        }

        private suspend fun verifyPassword(
            password: Password,
            passwordHash: String,
        ): Boolean = withContext(Dispatchers.Default) {
            BCrypt
                .verifyer()
                .verify(password.login.toCharArray(), passwordHash.toCharArray())
                .verified
        }
    }
}
