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
import arrow.core.Either
import org.hnau.bagent.ui.common.InstallationId
import org.hnau.bagent.ui.common.LoggedState
import org.hnau.bagent.ui.common.LogoutedState
import org.hnau.bagent.ui.common.RootState
import org.hnau.bagent.ui.common.auth.Credentials
import org.hnau.bagent.ui.common.auth.Login
import org.hnau.bagent.ui.common.auth.Password
import org.hnau.remotestate.client.RemoteConnectionState
import org.hnau.remotestate.client.connectRemoteState
import org.hnau.remotestate.common.RemoteState
import org.hnau.remotestate.common.invoke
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
        installationId: InstallationId,
    ): RemoteState<Either<LogoutedState, LoggedState>> {
        val root = connectRemoteState(
            scope = scope,
            url = "ws://localhost:$port${RootState.path}",
            serializer = RootState.serializer(),
        ).awaitRoot()
        root.phase.state.value
            .let { it as RootState.Phase.Unidentified }
            .identify(installationId)
        return root.phase.state
            .filterIsInstance<RootState.Phase.Identified>()
            .first()
            .state
    }

    private suspend fun StateFlow<RemoteConnectionState<RootState>>.awaitRoot(): RootState =
        filterIsInstance<RemoteConnectionState.Connected<RootState>>().first().root

    @Test
    fun loginSurvivesServerRestartAndLogoutResetsIt(): Unit = runBlocking {
        val dbFile = Files.createTempFile("bagent", ".sqlite").toFile()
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
                val startServer: suspend (Job) -> Int = { serverJob ->
                    val serverPort = ServerSocket(0).use { it.localPort }
                    handleUIServer(
                        scope = CoroutineScope(scope.coroutineContext + serverJob),
                        dependencies = HandleUIServerDependenciesImpl(
                            uiServerPort = serverPort,
                            dbAccessor = dbAccessor,
                            installationLifetime = 30.days,
                            usersStorage = usersStorage,
                        ),
                    )
                    serverPort
                }

                val installationId = InstallationId.new()

                val firstServer = Job(job)
                val firstPort = startServer(firstServer)
                val firstConnection = Job(job)
                val first = client.connectRoot(CoroutineScope(coroutineContext + firstConnection), firstPort, installationId)
                val logouted = first.state.value.leftOrNull()!!
                assertFalse(logouted.login(credentials("test", "wrong")))
                assertFalse(logouted.login(credentials("unknown", "secret")))
                assertTrue(logouted.login(credentials("test", "secret")))
                first.state.first { it.isRight() }
                firstConnection.cancel()
                firstServer.cancel()

                val port = startServer(Job(job))

                val secondConnection = Job(job)
                val second = client.connectRoot(CoroutineScope(coroutineContext + secondConnection), port, installationId)
                val logged = second.state.value.getOrNull()!!
                logged.logout()
                second.state.first { it.isLeft() }
                secondConnection.cancel()

                val thirdConnection = Job(job)
                val third = client.connectRoot(CoroutineScope(coroutineContext + thirdConnection), port, installationId)
                assertTrue(third.state.value.isLeft())

                val otherConnection = Job(job)
                val other = client.connectRoot(CoroutineScope(coroutineContext + otherConnection), port, InstallationId.new())
                assertTrue(other.state.value.isLeft())
            }
        } finally {
            job.cancel()
            client.close()
            dbFile.delete()
        }
    }
}
