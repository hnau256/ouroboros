package org.hnau.ouroboros.dialog.impl

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import arrow.core.toNonEmptyListOrNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.hnau.commons.kotlin.Timestamped
import org.hnau.ouroboros.dialog.api.DialogId
import org.hnau.ouroboros.dialog.api.DialogJson
import org.hnau.ouroboros.dialog.api.DialogToolId
import org.hnau.ouroboros.dialog.api.ToolCallId
import org.hnau.ouroboros.dialog.api.handler.DialogHandler
import org.hnau.ouroboros.dialog.api.message.AssistantPart
import org.hnau.ouroboros.dialog.api.message.DialogMessage
import org.hnau.ouroboros.dialog.api.message.DialogToolResult
import org.hnau.ouroboros.dialog.api.message.fold
import org.hnau.ouroboros.dialog.api.message.foldRaw
import org.hnau.ouroboros.dialog.api.processor.DialogsProcessor
import org.hnau.ouroboros.dialog.api.processor.DialogSnapshot
import org.hnau.ouroboros.dialog.api.processor.fold
import org.hnau.ouroboros.dialog.api.storage.DialogMessageUpdate
import org.hnau.ouroboros.dialog.api.storage.DialogRecord
import org.hnau.ouroboros.dialog.api.storage.DialogStorage
import org.hnau.ouroboros.dialog.api.tool.DialogTool
import org.hnau.ouroboros.dialog.api.tool.DialogToolDescription
import org.hnau.ouroboros.dialog.api.tool.LlmDescription
import org.hnau.ouroboros.dialog.api.tool.StateToolResult
import org.hnau.ouroboros.dialog.api.tool.statelessTool
import org.hnau.ouroboros.dialog.api.tool.stateBasedTool
import org.hnau.ouroboros.dialog.api.tool.toJsonSchema
import org.hnau.ouroboros.dialog.api.transport.DialogError
import org.hnau.ouroboros.dialog.api.transport.DialogTransport
import org.hnau.ouroboros.dto.user.UserId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

internal class DialogsProcessorTest {

    @Serializable
    private data class TestState(
        val memory: List<String> = emptyList(),
    )

    @Serializable
    private data class AddArgument(
        @LlmDescription("Record content")
        val content: String,
    )

    @Serializable
    private data class PingArgument(
        @LlmDescription("Ping value")
        val value: Int,
    )

    @Serializable
    private data class SchemaArgument(
        @LlmDescription("The content")
        val content: String,
        val count: Int = 0,
    )

    private fun testHandler(
        onDialogCompleted: suspend (DialogId, DialogSnapshot<TestState>) -> Unit = { _, _ -> },
    ): DialogHandler<TestState> = DialogHandler(
        stateSerializer = TestState.serializer(),
        onDialogCompleted = onDialogCompleted,
        tools = {
            listOf(
                stateBasedTool<TestState, AddArgument, String>(
                    id = DialogToolId("memory_add"),
                    description = "Add a memory record.",
                    argumentsSerializer = AddArgument.serializer(),
                    resultSerializer = String.serializer(),
                ) { currentState, argument ->
                    Result.success(
                        StateToolResult(
                            newState = currentState.copy(memory = currentState.memory + argument.content),
                            output = argument.content,
                        )
                    )
                },
                statelessTool<TestState, PingArgument, Int>(
                    id = DialogToolId("ping"),
                    description = "Ping the user.",
                    argumentsSerializer = PingArgument.serializer(),
                    resultSerializer = Int.serializer(),
                ) { argument ->
                    Result.success(argument.value)
                },
                statelessTool<TestState, Unit, String>(
                    id = DialogToolId("fail"),
                    description = "Always fail.",
                    argumentsSerializer = Unit.serializer(),
                    resultSerializer = String.serializer(),
                ) {
                    Result.failure(IllegalStateException("fail requested"))
                },
            )
        },
    )

    private class FakeTransport {

        val requests = mutableListOf<Request>()

        data class Request(
            val messages: List<DialogMessage>,
            val tools: List<DialogToolDescription>,
        )

        private val responses = ArrayDeque<Either<DialogError, DialogMessage.Assistant>>()

        val api: DialogTransport = DialogTransport(
            request = ::request,
        )

        fun enqueue(assistant: DialogMessage.Assistant) {
            responses.addLast(assistant.right())
        }

        fun enqueueError(error: DialogError) {
            responses.addLast(error.left())
        }

        private suspend fun request(
            messages: List<DialogMessage>,
            tools: List<DialogToolDescription>,
        ): Either<DialogError, DialogMessage.Assistant> {
            requests += Request(
                messages = messages,
                tools = tools,
            )
            return responses.removeFirstOrNull()
                ?: error("No transport response queued")
        }
    }

    private class MemoryStorage {

        private data class Stored(
            val userId: UserId,
            val state: String,
            val messages: List<Timestamped<DialogMessage>>,
        )

        private var dialogs: Map<DialogId, Stored> = emptyMap()

        private var lastTimestampMs: Long = 0

        val api: DialogStorage = DialogStorage(
            readDialogRecords = ::readDialogRecords,
            readDialogRecord = ::readDialogRecord,
            readMessages = ::readMessages,
            createDialog = ::createDialog,
            appendMessage = ::appendMessage,
            updateDialog = ::updateDialog,
        )

        fun state(dialogId: DialogId): String = dialogs.getValue(dialogId).state

        private fun nextTimestamp(): Instant {
            val now = Clock.System.now().toEpochMilliseconds()
            lastTimestampMs = maxOf(now, lastTimestampMs + 1)
            return Instant.fromEpochMilliseconds(lastTimestampMs)
        }

        private suspend fun readDialogRecords(userId: UserId): Map<DialogId, DialogRecord> =
            dialogs.entries.fold(
                initial = emptyMap(),
            ) { result, entry ->
                if (entry.value.userId != userId) {
                    return@fold result
                }
                result + (
                    entry.key to DialogRecord(
                        state = entry.value.state,
                        lastMessage = entry.value.messages.lastOrNull(),
                    )
                )
            }

        private suspend fun readDialogRecord(
            userId: UserId,
            dialogId: DialogId,
        ): DialogRecord? = dialogs[dialogId]
            ?.takeIf { stored -> stored.userId == userId }
            ?.let { stored ->
                DialogRecord(
                    state = stored.state,
                    lastMessage = stored.messages.lastOrNull(),
                )
            }

        private suspend fun readMessages(dialogId: DialogId): List<Timestamped<DialogMessage>> =
            dialogs.getValue(dialogId).messages

        private suspend fun createDialog(
            userId: UserId,
            dialogId: DialogId,
            state: String,
            initialMessages: List<DialogMessage>,
        ): List<Timestamped<DialogMessage>> {
            val messages = initialMessages.map { message ->
                Timestamped(
                    timestamp = nextTimestamp(),
                    value = message,
                )
            }
            dialogs = dialogs + (
                dialogId to Stored(
                    userId = userId,
                    state = state,
                    messages = messages,
                )
            )
            return messages
        }

        private suspend fun appendMessage(
            dialogId: DialogId,
            message: DialogMessage,
        ): Timestamped<DialogMessage> {
            val stored = dialogs.getValue(dialogId)
            val timestamped = Timestamped(
                timestamp = nextTimestamp(),
                value = message,
            )
            dialogs = dialogs + (
                dialogId to stored.copy(messages = stored.messages + timestamped)
            )
            return timestamped
        }

        private suspend fun updateDialog(
            dialogId: DialogId,
            state: String,
            messageUpdate: DialogMessageUpdate?,
        ) {
            val stored = dialogs.getValue(dialogId)
            val updatedMessages = messageUpdate
                ?.let { update ->
                    stored.messages.map { timestamped ->
                        if (timestamped.timestamp == update.timestamp) {
                            Timestamped(
                                timestamp = timestamped.timestamp,
                                value = update.message,
                            )
                        } else {
                            timestamped
                        }
                    }
                }
                ?: stored.messages
            dialogs = dialogs + (
                dialogId to stored.copy(
                    state = state,
                    messages = updatedMessages,
                )
            )
        }
    }

    private fun assistant(
        vararg parts: AssistantPart,
    ): DialogMessage.Assistant = DialogMessage.Assistant(parts = parts.toList())

    private fun toolCall(
        callId: String,
        toolId: String,
        arguments: JsonObject,
    ): AssistantPart.ToolCall = AssistantPart.ToolCall(
        callId = ToolCallId(callId),
        toolId = DialogToolId(toolId),
        arguments = arguments,
    )

    private suspend fun awaitCondition(
        condition: suspend () -> Boolean,
    ) {
        withTimeout(5_000) {
            while (!condition()) {
                delay(10)
            }
        }
    }

    @Test
    fun `dialog processes tool calls and completes on plain assistant message`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val storage = MemoryStorage()
        val transport = FakeTransport()
        val processor = DialogsProcessorImpl.create(
            scope = scope,
            userId = UserId.new(),
            handler = testHandler(),
            transport = transport.api,
            storage = storage.api,
        )

        transport.enqueue(
            assistant(
                toolCall(
                    callId = "call-1",
                    toolId = "memory_add",
                    arguments = buildJsonObject { put("content", JsonPrimitive("hello")) },
                ),
                toolCall(
                    callId = "call-2",
                    toolId = "ping",
                    arguments = buildJsonObject { put("value", JsonPrimitive(7)) },
                ),
            ),
        )
        transport.enqueue(
            assistant(AssistantPart.Text("done")),
        )

        val dialogId = processor.startDialog(
            TestState(),
            listOf(
                DialogMessage.Request(
                    role = DialogMessage.Request.Role.User,
                    content = "start",
                ),
            ),
        )

        awaitCondition {
            transport.requests.size == 2 && storage.api.readMessages(dialogId).size == 3
        }

        val messages = storage.api.readMessages(dialogId).map(Timestamped<DialogMessage>::value)
        assertEquals(3, messages.size)
        val toolMessage = messages[1].fold(
            ifRequest = { _, _ -> error("Expected assistant message") },
            ifAssistant = { parts -> parts },
        )
        val toolCalls = toolMessage.mapNotNull { part ->
            part.foldRaw(
                ifText = { null },
                ifReasoning = { null },
                ifToolCall = { it },
            )
        }
        val addCall = toolCalls.first { call -> call.callId == ToolCallId("call-1") }
        val pingCall = toolCalls.first { call -> call.callId == ToolCallId("call-2") }
        val addResult = addCall.result ?: error("Add call result is missing")
        assertFalse(addResult.isError)
        assertEquals("\"hello\"", addResult.content)
        val pingResult = pingCall.result ?: error("Ping call result is missing")
        assertFalse(pingResult.isError)
        assertEquals("7", pingResult.content)

        assertEquals(2, transport.requests.size)
        assertEquals(3, transport.requests[0].tools.size)
        val storedState = DialogJson.decodeFromString(TestState.serializer(), storage.state(dialogId))
        assertEquals(listOf("hello"), storedState.memory)
        val addSchema = transport.requests[0].tools
            .first { description -> description.id == DialogToolId("memory_add") }
            .argumentsSchema
        assertEquals(
            "Record content",
            addSchema["properties"]
                ?.jsonObject
                ?.get("content")
                ?.jsonObject
                ?.get("description")
                ?.jsonPrimitive
                ?.content,
        )
        scope.cancel()
    }

    @Test
    fun `active contains dialog while waiting for transport`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val storage = MemoryStorage()
        val response = CompletableDeferred<DialogMessage.Assistant>()
        val transport = DialogTransport(
            request = { _, _ -> response.await().right() },
        )
        val processor = DialogsProcessorImpl.create(
            scope = scope,
            userId = UserId.new(),
            handler = testHandler(),
            transport = transport,
            storage = storage.api,
        )

        val dialogId = processor.startDialog(
            TestState(memory = listOf("a")),
            listOf(
                DialogMessage.Request(
                    role = DialogMessage.Request.Role.User,
                    content = "event",
                ),
            ),
        )
        val activeDialog = withTimeout(5_000) {
            processor.active.first { active -> active[dialogId] != null }.getValue(dialogId)
        }
        val dialogState = activeDialog.state.value.fold(
            ifSuccess = { snapshot -> snapshot },
            ifError = { _, _ -> error("Dialog must be successful") },
        )
        assertEquals(TestState(memory = listOf("a")), dialogState.state)
        assertEquals(1, storage.api.readMessages(dialogId).size)

        response.complete(assistant(AssistantPart.Text("done")))
        awaitCondition {
            storage.api.readMessages(dialogId).size == 2 && processor.active.value[dialogId] == null
        }
        scope.cancel()
    }

    @Test
    fun `message limit completes dialog without error`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val storage = MemoryStorage()
        val transport = FakeTransport()
        val completedSnapshots = mutableListOf<DialogSnapshot<TestState>>()
        val processor = DialogsProcessorImpl.create(
            scope = scope,
            userId = UserId.new(),
            handler = testHandler(
                onDialogCompleted = { _, snapshot -> completedSnapshots += snapshot },
            ),
            transport = transport.api,
            storage = storage.api,
            maxIterations = 1,
        )
        val dialogId = processor.startDialog(
            TestState(),
            listOf(
                DialogMessage.Request(
                    role = DialogMessage.Request.Role.User,
                    content = "event",
                ),
            ),
        )
        awaitCondition {
            completedSnapshots.size == 1 && processor.active.value[dialogId] == null
        }
        assertTrue(transport.requests.toNonEmptyListOrNull() == null)
        val messages = storage.api.readMessages(dialogId)
        assertEquals(2, messages.size)
        val lastIsEmptyAssistant = messages.last().value.fold(
            ifRequest = { _, _ -> false },
            ifAssistant = { parts -> parts.toNonEmptyListOrNull() == null },
        )
        assertTrue(lastIsEmptyAssistant)
        assertEquals(TestState(), completedSnapshots.single().state)
        scope.cancel()
    }

    @Test
    fun `appendMessage waits until active dialog completes`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val storage = MemoryStorage()
        val firstResponse = CompletableDeferred<DialogMessage.Assistant>()
        var requestCount = 0
        val transport = DialogTransport(
            request = { _, _ ->
                requestCount++
                if (requestCount == 1) {
                    firstResponse.await().right()
                } else {
                    assistant(AssistantPart.Text("second")).right()
                }
            },
        )
        val processor = DialogsProcessorImpl.create(
            scope = scope,
            userId = UserId.new(),
            handler = testHandler(),
            transport = transport,
            storage = storage.api,
        )
        val dialogId = processor.startDialog(
            TestState(),
            listOf(
                DialogMessage.Request(
                    role = DialogMessage.Request.Role.User,
                    content = "first",
                ),
            ),
        )
        withTimeout(5_000) {
            processor.active.first { active -> active[dialogId] != null }
        }
        val appendJob = launch {
            processor.appendMessage(
                dialogId,
                DialogMessage.Request(
                    role = DialogMessage.Request.Role.User,
                    content = "second",
                ),
            )
        }
        delay(100)
        assertFalse(appendJob.isCompleted)
        firstResponse.complete(assistant(AssistantPart.Text("first done")))
        appendJob.join()
        awaitCondition {
            storage.api.readMessages(dialogId).size == 4 &&
                processor.active.value[dialogId] == null
        }
        assertTrue(requestCount == 2)
        scope.cancel()
    }

    @Test
    fun `dialog exposes error state with retry`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val storage = MemoryStorage()
        val transport = FakeTransport()
        val processor = DialogsProcessorImpl.create(
            scope = scope,
            userId = UserId.new(),
            handler = testHandler(),
            transport = transport.api,
            storage = storage.api,
        )

        transport.enqueueError(DialogError("failed"))
        val dialogId = processor.startDialog(
            TestState(),
            listOf(
                DialogMessage.Request(
                    role = DialogMessage.Request.Role.User,
                    content = "event",
                ),
            ),
        )
        val failedDialog = withTimeout(5_000) {
            processor.active.first { active -> active[dialogId] != null }.getValue(dialogId)
        }
        val retry = withTimeout(5_000) {
            failedDialog.state.first { state ->
                state.fold(
                    ifSuccess = { false },
                    ifError = { _, _ -> true },
                )
            }.fold(
                ifSuccess = { error("Dialog must have error") },
                ifError = { _, retry -> retry },
            )
        }

        transport.enqueue(assistant(AssistantPart.Text("done")))
        retry()
        awaitCondition {
            storage.api.readMessages(dialogId).size == 2 &&
                processor.active.value[dialogId] == null
        }
        scope.cancel()
    }

    @Test
    fun `completed dialog can be resumed by appending user message`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val storage = MemoryStorage()
        val transport = FakeTransport()
        val processor = DialogsProcessorImpl.create(
            scope = scope,
            userId = UserId.new(),
            handler = testHandler(),
            transport = transport.api,
            storage = storage.api,
        )

        transport.enqueue(assistant(AssistantPart.Text("first")))
        val dialogId = processor.startDialog(
            TestState(memory = listOf("a")),
            listOf(
                DialogMessage.Request(
                    role = DialogMessage.Request.Role.User,
                    content = "first event",
                ),
            ),
        )
        awaitCondition {
            transport.requests.size == 1 && storage.api.readMessages(dialogId).size == 2
        }

        transport.enqueue(assistant(AssistantPart.Text("second")))
        processor.appendMessage(
            dialogId,
            DialogMessage.Request(
                role = DialogMessage.Request.Role.User,
                content = "subagent result",
            ),
        )
        awaitCondition {
            transport.requests.size == 2 && storage.api.readMessages(dialogId).size == 4
        }

        assertEquals(2, transport.requests.size)
        assertEquals(3, transport.requests[1].messages.size)
        assertEquals(4, storage.api.readMessages(dialogId).size)
        scope.cancel()
    }

    @Test
    fun `processor restores active dialog from storage on create`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val userId = UserId.new()
        val storage = MemoryStorage()
        val dialogId = DialogId.new()
        val createdMessages = storage.api.createDialog(
            userId,
            dialogId,
            DialogJson.encodeToString(TestState.serializer(), TestState()),
            listOf(
                DialogMessage.Request(
                    role = DialogMessage.Request.Role.User,
                    content = "pending",
                ),
            ),
        )
        assertEquals(1, createdMessages.size)

        val transport = FakeTransport()
        transport.enqueue(assistant(AssistantPart.Text("done")))
        val completedSnapshots = mutableListOf<DialogSnapshot<TestState>>()
        val processor = DialogsProcessorImpl.create(
            scope = scope,
            userId = userId,
            handler = testHandler(
                onDialogCompleted = { _, snapshot -> completedSnapshots += snapshot },
            ),
            transport = transport.api,
            storage = storage.api,
        )
        awaitCondition {
            transport.requests.size == 1 && storage.api.readMessages(dialogId).size == 2
        }

        assertEquals(1, transport.requests.size)
        assertEquals(2, storage.api.readMessages(dialogId).size)
        assertEquals(TestState(), completedSnapshots.single().state)
        scope.cancel()
    }

    @Test
    fun `json schema includes field descriptions and required fields`() {
        val schema = SchemaArgument.serializer().descriptor.toJsonSchema()
        val properties = schema.getValue("properties").jsonObject
        val content = properties.getValue("content").jsonObject
        assertEquals("The content", content.getValue("description").jsonPrimitive.content)
        val required = schema.getValue("required").jsonArray
        assertEquals(listOf("content"), required.map { it.jsonPrimitive.content })
    }
}
