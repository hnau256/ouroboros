package org.hnau.ouroboros.dialog.impl

import arrow.core.nonEmptyListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import org.hnau.commons.kotlin.Timestamped
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.dialog.api.DialogId
import org.hnau.ouroboros.dialog.api.DialogToolId
import org.hnau.ouroboros.dialog.api.handler.DialogHandler
import org.hnau.ouroboros.dialog.api.message.DialogMessage
import org.hnau.ouroboros.dialog.api.message.fold
import org.hnau.ouroboros.dialog.api.message.foldRaw
import org.hnau.ouroboros.dialog.api.processor.DialogsProcessor
import org.hnau.ouroboros.dialog.api.processor.DialogSnapshot
import org.hnau.ouroboros.dialog.api.processor.fold
import org.hnau.ouroboros.dialog.api.tool.DialogTool
import org.hnau.ouroboros.dialog.api.tool.DialogToolExecution
import org.hnau.ouroboros.dialog.api.tool.LlmDescription
import org.hnau.ouroboros.dialog.api.tool.StateToolResult
import org.hnau.ouroboros.dialog.api.transport.DialogTransport
import org.hnau.ouroboros.dto.llm.LLMConnectionConfig
import org.hnau.ouroboros.dto.llm.LLMProviderConfig
import org.hnau.ouroboros.dto.llm.ModelId
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.koog.createKoog
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Clock

private const val REAL_LLM_TIMEOUT_MILLIS = 300_000L

@Serializable
private data class RealLlmState(
    val items: List<String> = emptyList(),
)

@Serializable
private data class AddItemArguments(
    @LlmDescription("Item content to add")
    val content: String,
)

internal class RealLlmDialogTest {

    @Test
    fun `dialog works end to end with real llm`() = runBlocking {
        testDialogWithRealLlm(
            llmConnectionConfig = LLMConnectionConfig(
                provider = LLMProviderConfig.Ollama(),
                modelId = ModelId.create("qwen3.8"),
            ),
        )
    }
}

internal suspend fun testDialogWithRealLlm(
    llmConnectionConfig: LLMConnectionConfig,
) {
    val dbFile = Files.createTempFile("ouroboros-real-llm-dialog-", ".sqlite").toFile()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    try {
        val dbAccessor = DBAccessor.create(dbFile)
        val userId = UserId.new()
        dbAccessor.withConnection { connection ->
            connection
                .prepareStatement("INSERT INTO users (user_id) VALUES (?)")
                .apply {
                    setString(1, userId.let(UserId.stringMapper.reverse))
                }
                .use { statement -> statement.executeUpdate() }
        }
        val storage = SqliteDialogStorage(
            dbAccessor = dbAccessor,
            clock = Clock.System,
        ).api
        val completion = CompletableDeferred<DialogSnapshot<RealLlmState>>()
        val handler = DialogHandler(
            stateSerializer = RealLlmState.serializer(),
            tools = {
                listOf(
                    DialogTool<RealLlmState, AddItemArguments, String>(
                        id = DialogToolId("add_item"),
                        description = "Add an item to the list.",
                        argumentsSerializer = AddItemArguments.serializer(),
                        resultSerializer = String.serializer(),
                        execution = DialogToolExecution.StateBased(
                            execute = { state, arguments ->
                                Result.success(
                                    StateToolResult(
                                        newState = state.copy(items = state.items + arguments.content),
                                        output = "Added ${arguments.content}",
                                    )
                                )
                            },
                        ),
                    ),
                )
            },
            onDialogCompleted = { _, snapshot ->
                completion.complete(snapshot)
            },
        )
        val processor = DialogsProcessorImpl.create(
            scope = scope,
            userId = userId,
            handler = handler,
            transport = DialogTransport.createKoog(llmConnectionConfig),
            storage = storage,
        )
        val dialogId = processor.startDialog(
            RealLlmState(),
            nonEmptyListOf(
                DialogMessage.Request(
                    role = DialogMessage.Request.Role.System,
                    content = "You are a precise assistant. Use the provided tools when the user asks for an action.",
                ),
                DialogMessage.Request(
                    role = DialogMessage.Request.Role.User,
                    content = "Add \"hello\" to the list with the add_item tool, then confirm that it is added.",
                ),
            ),
        )
        val completedSnapshot = awaitDialogSnapshot(
            processor = processor,
            dialogId = dialogId,
            completion = completion,
        )
        assertEquals(
            RealLlmState(items = listOf("hello")),
            completedSnapshot.state,
        )
        assertNull(processor.active.value[dialogId])
        val messages = storage
            .readMessages(dialogId)
            .map(Timestamped<DialogMessage>::value)
        assertEquals(
            completedSnapshot.lastMessage.value,
            messages.lastOrNull(),
        )
        val toolCalls = messages.flatMap { message ->
            message.fold(
                ifRequest = { _, _ -> emptyList() },
                ifAssistant = { parts ->
                    parts.mapNotNull { part ->
                        part.foldRaw(
                            ifText = { null },
                            ifReasoning = { null },
                            ifToolCall = { toolCall -> toolCall },
                        )
                    }
                },
            )
        }
        assertEquals(1, toolCalls.size)
        val toolCall = toolCalls.single()
        assertEquals(DialogToolId("add_item"), toolCall.toolId)
        val toolResult = toolCall.result ?: error("Tool call must have a result")
        assertFalse(toolResult.isError)
        assertFalse(messages.last().isActive())
    } finally {
        scope.cancel()
        dbFile.delete()
    }
}

private suspend fun awaitDialogSnapshot(
    processor: DialogsProcessor<RealLlmState>,
    dialogId: DialogId,
    completion: CompletableDeferred<DialogSnapshot<RealLlmState>>,
): DialogSnapshot<RealLlmState> = withTimeout(REAL_LLM_TIMEOUT_MILLIS) {
    flow<DialogSnapshot<RealLlmState>> {
        while (true) {
            if (completion.isCompleted) {
                emit(completion.await())
                return@flow
            }
            val dialog = processor.active.value[dialogId]
            if (dialog != null) {
                dialog.state.value.fold(
                    ifSuccess = {},
                    ifError = { error, _ ->
                        error("Dialog failed with LLM error: ${error.message}")
                    },
                )
            }
            delay(100)
        }
    }.first()
}
