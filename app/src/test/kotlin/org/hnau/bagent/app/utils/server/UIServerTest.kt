package org.hnau.bagent.app.utils.server

import at.favre.lib.crypto.bcrypt.BCrypt
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.WebSockets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.hnau.bagent.db.UsersStorage
import org.hnau.bagent.db.UsersStorageDependenciesImpl
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dto.user.UserId
import org.hnau.bagent.ui.common.RootState
import org.hnau.bagent.ui.common.auth.Credentials
import org.hnau.bagent.ui.common.auth.Login
import org.hnau.bagent.ui.common.auth.Password
import org.hnau.remotestate.SessionId
import org.hnau.remotestate.client.RemoteConnectionState
import org.hnau.remotestate.client.connectRemoteState
import org.hnau.remotestate.invoke
import java.net.ServerSocket
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds

class UIServerTest {

    private fun credentials(
        login: String,
        password: String,
    ): Credentials = Credentials(
        login = Login.createOrError(login).getOrNull()!!,
        password = Password.createOrError(password).getOrNull()!!,
    )

    private suspend fun DBAccessor.addPasswordCredentials(
        login: String,
        password: String,
        userId: UserId,
    ) {
        withConnection { connection ->
            connection
                .prepareStatement("INSERT INTO password_credentials (login, user_id, password_hash) VALUES (?, ?, ?)")
                .use { statement ->
                    statement.setString(1, login)
                    statement.setString(2, userId.let(UserId.stringMapper.reverse))
                    statement.setString(3, BCrypt.withDefaults().hashToString(4, password.toCharArray()))
                    statement.executeUpdate()
                }
        }
    }

    private suspend fun HttpClient.connectRoot(
        scope: CoroutineScope,
        port: Int,
        sessionId: SessionId,
    ): RootState = connectRemoteState(
        scope = scope,
        baseUrl = "ws://localhost:$port",
        sessionId = sessionId,
        serializer = RootState.serializer(),
    ).awaitRoot()

    private suspend fun StateFlow<RemoteConnectionState<RootState>>.awaitRoot(): RootState =
        filterIsInstance<RemoteConnectionState.Connected<RootState>>().first().root

    @Test
    fun loginSurvivesReconnectAndLogoutResetsIt(): Unit = runBlocking {
        val dbFile = Files.createTempFile("bagent", ".sqlite").toFile()
        val port = ServerSocket(0).use { it.localPort }
        val client = HttpClient(CIO) { install(WebSockets) }
        val job = Job(coroutineContext[Job])
        try {
            withTimeout(30.seconds) {
                val scope = CoroutineScope(coroutineContext + job)
                val dbAccessor = DBAccessor.create(databaseFile = dbFile)
                val usersStorage = UsersStorage.create(
                    dependencies = UsersStorageDependenciesImpl(dbAccessor = dbAccessor),
                )
                dbAccessor.addPasswordCredentials(
                    login = "test",
                    password = "secret",
                    userId = usersStorage.createUser(),
                )
                handleUIServer(
                    scope = scope,
                    dependencies = HandleUIServerDependenciesImpl(
                        uiServerPort = port,
                        dbAccessor = dbAccessor,
                        sessionLifetime = 30.days,
                        usersStorage = usersStorage,
                    ),
                )

                val sessionId = SessionId.new()

                val firstConnection = Job(job)
                val first = client.connectRoot(CoroutineScope(coroutineContext + firstConnection), port, sessionId)
                val logouted = first.state.state.value.leftOrNull()!!
                assertFalse(logouted.login(credentials("test", "wrong")))
                assertFalse(logouted.login(credentials("unknown", "secret")))
                assertTrue(logouted.login(credentials("test", "secret")))
                first.state.state.first { it.isRight() }
                firstConnection.cancel()

                val secondConnection = Job(job)
                val second = client.connectRoot(CoroutineScope(coroutineContext + secondConnection), port, sessionId)
                val logged = second.state.state.value.getOrNull()!!
                logged.logout()
                second.state.state.first { it.isLeft() }
                secondConnection.cancel()

                val thirdConnection = Job(job)
                val third = client.connectRoot(CoroutineScope(coroutineContext + thirdConnection), port, sessionId)
                assertTrue(third.state.state.value.isLeft())

                val otherConnection = Job(job)
                val other = client.connectRoot(CoroutineScope(coroutineContext + otherConnection), port, SessionId.new())
                assertTrue(other.state.state.value.isLeft())
            }
        } finally {
            job.cancel()
            client.close()
            dbFile.delete()
        }
    }
}
