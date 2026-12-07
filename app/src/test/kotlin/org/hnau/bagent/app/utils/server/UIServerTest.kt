package org.hnau.bagent.app.utils.server

import arrow.core.Either
import arrow.core.NonEmptyList
import arrow.core.left
import arrow.core.right
import at.favre.lib.crypto.bcrypt.BCrypt
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.WebSockets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.hnau.bagent.db.utils.DBAccessor
import org.hnau.bagent.dto.llm.LLMConnectionConfig
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.user.UserId
import org.hnau.bagent.llm.api.LLM
import org.hnau.bagent.llm.api.LLMAnswerPart
import org.hnau.bagent.llm.api.LLMMessage
import org.hnau.bagent.llm.api.ToolDescriptor
import org.hnau.bagent.processor.UsersProcessor
import org.hnau.bagent.processor.UsersProcessorDependenciesImpl
import org.hnau.bagent.ui.common.InstallationId
import org.hnau.bagent.ui.common.LoggedState
import org.hnau.bagent.ui.common.LogoutedState
import org.hnau.bagent.ui.common.RootState
import org.hnau.bagent.ui.common.auth.Credentials
import org.hnau.bagent.ui.common.auth.Login
import org.hnau.bagent.ui.common.auth.Password
import org.hnau.remotestate.client.ConnectionState
import org.hnau.remotestate.client.connectRemoteState
import org.hnau.remotestate.common.RemoteState
import org.hnau.remotestate.common.invoke
import java.net.ServerSocket
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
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

    private suspend fun HttpClient.withRoot(
        scope: CoroutineScope,
        port: Int,
        installationId: InstallationId,
        block: suspend (RemoteState<Either<LogoutedState, LoggedState>>) -> Unit,
    ) {
        val connected = connectRemoteState(
            scope = scope,
            url = "ws://localhost:$port${RootState.path}",
            serializer = RootState.serializer(),
        )
            .filterIsInstance<ConnectionState.Connected<RootState>>()
            .first()
        val phase = connected.root.phase.state
        phase.value
            .let { it as RootState.Phase.Unidentified }
            .identify(installationId)
        block(
            phase
                .filterIsInstance<RootState.Phase.Identified>()
                .first()
                .state
        )
        scope.cancel()
    }

    @Test
    fun loginSurvivesServerRestartAndLogoutResetsIt(): Unit = runBlocking {
        val dbFile = Files.createTempFile("bagent", ".sqlite").toFile()
        val client = HttpClient(CIO) { install(WebSockets) }
        val job = Job(coroutineContext[Job])
        try {
            withTimeout(30.seconds) {
                val scope = CoroutineScope(coroutineContext + job)
                val dbAccessor = DBAccessor.create(databaseFile = dbFile)
                val usersProcessor = UsersProcessor.create(
                    scope = scope,
                    dependencies = UsersProcessorDependenciesImpl(
                        dbAccessor = dbAccessor,
                        llm = UnavailableLLM,
                        strings = UsersProcessor.Strings(
                            llmNotConfigured = "LLM is not configured",
                            userNotFound = "User is not found",
                            mainCircleSystemPrompt = "Test assistant",
                            mainCircleMemory = { _, _ -> "Test memory" },
                        ),
                    ),
                )
                dbAccessor.addPasswordCredentials(
                    login = "test",
                    password = "secret",
                    userId = usersProcessor.createUser(),
                )
                val startServer: suspend (Job) -> Int = { serverJob ->
                    val serverPort = ServerSocket(0).use { it.localPort }
                    handleUIServer(
                        scope = CoroutineScope(scope.coroutineContext + serverJob),
                        dependencies = HandleUIServerDependenciesImpl(
                            uiServerPort = serverPort,
                            dbAccessor = dbAccessor,
                            sessionLifetime = 30.days,
                            usersProcessor = usersProcessor,
                        ),
                    )
                    serverPort
                }

                val installationId = InstallationId.new()

                val firstServer = Job(job)
                val firstPort = startServer(firstServer)
                val unknownCredentials = LogoutedState.LoginError.UnknownCredentials.left()
                client.withRoot(CoroutineScope(coroutineContext + Job(job)), firstPort, installationId) { first ->
                    val logouted = first.state.value.leftOrNull()!!
                    assertEquals(unknownCredentials, logouted.login(credentials("test", "wrong")))
                    assertEquals(unknownCredentials, logouted.login(credentials("unknown", "secret")))
                    assertEquals(Unit.right(), logouted.login(credentials("test", "secret")))
                    first.state.first { it.isRight() }
                }
                firstServer.cancelAndJoin()

                val port = startServer(Job(job))

                client.withRoot(CoroutineScope(coroutineContext + Job(job)), port, installationId) { second ->
                    second.state.value.getOrNull()!!.logout()
                    second.state.first { it.isLeft() }
                }

                client.withRoot(CoroutineScope(coroutineContext + Job(job)), port, installationId) { third ->
                    assertTrue(third.state.value.isLeft())
                }

                client.withRoot(CoroutineScope(coroutineContext + Job(job)), port, InstallationId.new()) { other ->
                    assertTrue(other.state.value.isLeft())
                }
            }
        } finally {
            job.cancel()
            client.close()
            dbFile.delete()
        }
    }
}

private object UnavailableLLM : LLM {

    override suspend fun request(
        config: LLMConnectionConfig,
        messages: NonEmptyList<LLMMessage>,
        tools: List<ToolDescriptor>,
    ): Either<MarkDown, NonEmptyList<LLMAnswerPart>> = MarkDown("LLM is not available in tests").left()
}
