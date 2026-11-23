package org.hnau.bagent.ui.server.auth

import at.favre.lib.crypto.bcrypt.BCrypt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.hnau.bagent.db.PasswordCredentialsStorage
import org.hnau.bagent.db.SessionTokenHash
import org.hnau.bagent.db.SessionsStorage
import org.hnau.bagent.db.UserStorage
import org.hnau.bagent.db.UsersStorage
import org.hnau.bagent.dto.user.UserId
import org.hnau.bagent.ui.common.auth.Login
import org.hnau.bagent.ui.common.auth.Password
import org.hnau.bagent.ui.common.auth.SessionToken
import org.hnau.commons.gen.pipe.annotations.Pipe
import java.security.MessageDigest

class Authenticator(
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val usersStorage: UsersStorage

        val sessionsStorage: SessionsStorage

        val passwordCredentialsStorage: PasswordCredentialsStorage
    }

    fun resolve(
        sessionToken: SessionToken,
    ): UserStorage? = dependencies
        .sessionsStorage
        .find(tokenHash = sessionToken.hash())
        ?.let(dependencies.usersStorage::findUser)

    suspend fun authByLoginAndPassword(
        login: Login,
        password: Password,
    ): SessionToken? = dependencies
        .passwordCredentialsStorage
        .find(
            login = login.login,
        )
        .takeIf {
            verifyPassword(
                password = password,
                passwordHash = it?.passwordHash ?: dummyPasswordHash,
            )
        }
        ?.userId
        ?.let { userid -> createSession(userid) }

    private suspend fun createSession(
        userId: UserId,
    ): SessionToken {
        val sessionToken = SessionToken.new()
        dependencies.sessionsStorage.create(
            tokenHash = sessionToken.hash(),
            userId = userId,
        )
        return sessionToken
    }

    companion object {

        private const val BCryptCost = 12

        private val dummyPasswordHash: String by lazy {
            BCrypt
                .withDefaults()
                .hashToString(BCryptCost, SessionToken.new().toString().toCharArray())
        }

        private suspend fun verifyPassword(
            password: Password,
            passwordHash: String,
        ): Boolean = withContext(Dispatchers.Default) {
            BCrypt
                .verifyer()
                .verify(password.password.toCharArray(), passwordHash.toCharArray())
                .verified
        }

        private fun SessionToken.hash(): SessionTokenHash = MessageDigest
            .getInstance("SHA-256")
            .digest(let(SessionToken.stringMapper.reverse).toByteArray())
            .toHexString()
            .let(SessionTokenHash.stringMapper.direct)
    }
}
