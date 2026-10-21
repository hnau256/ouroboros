package org.hnau.bagent.ui.lib.client

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import org.hnau.bagent.ui.lib.ApiHandle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Serializable
private sealed interface TestHandle<O> : ApiHandle<O> {

    @Serializable
    @SerialName("echo")
    data class Echo(
        val value: Int,
    ) : TestHandle<Int> {

        override val responseSerializer: KSerializer<Int>
            get() = Int.serializer()
    }

    companion object {

        @Suppress("UNCHECKED_CAST")
        val serializer: KSerializer<TestHandle<*>> =
            serializer(typeSerial0 = Unit.serializer()) as KSerializer<TestHandle<*>>
    }
}

class ApiClientTest {

    private fun createClient(
        response: String,
        captured: (String) -> Unit = {},
    ): ApiClient {
        val engine = MockEngine { request ->
            captured((request.body as TextContent).text)
            respond(
                content = response,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        return ApiClient(
            httpClient = HttpClient(engine),
            baseUrl = "http://localhost",
            handleSerializer = TestHandle.serializer,
        )
    }

    @Test
    fun sendsHandleAndReturnsValue() = runBlocking {
        var body: String? = null
        val client = createClient(response = """{"value":7}""") { body = it }

        assertEquals(
            /* expected = */ 7,
            /* actual = */ client.call(TestHandle.Echo(value = 42)).getOrThrow(),
        )
        assertEquals(
            """{"type":"echo","value":42}""",
            body,
        )
    }

    @Test
    fun serverFailureBecomesResultFailure() = runBlocking {
        val client = createClient(response = """{"error":"boom"}""")

        assertEquals(
            /* expected = */ "boom",
            /* actual = */ client.call(TestHandle.Echo(value = 42)).exceptionOrNull()?.message,
        )
    }

    @Test
    fun networkFailureBecomesResultFailure() = runBlocking {
        val engine = MockEngine {
            throw IllegalStateException("network down")
        }
        val client = ApiClient(
            httpClient = HttpClient(engine),
            baseUrl = "http://localhost",
            handleSerializer = TestHandle.serializer,
        )

        assertTrue(client.call(TestHandle.Echo(value = 42)).isFailure)
    }
}
