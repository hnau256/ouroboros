package org.hnau.ouroboros.dialog.impl

import kotlinx.coroutines.runBlocking
import org.hnau.commons.kotlin.Timestamped
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.dialog.api.DialogId
import org.hnau.ouroboros.dialog.api.message.AssistantPart
import org.hnau.ouroboros.dialog.api.message.DialogMessage
import org.hnau.ouroboros.dialog.api.storage.DialogMessageUpdate
import org.hnau.ouroboros.dto.user.UserId
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock

internal class SqliteDialogStorageTest {

    @Test
    fun `stores and restores dialogs messages and state`() = runBlocking {
        val dbFile = Files.createTempFile("ouroboros-dialog-", ".sqlite").toFile()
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
            val dialogId = DialogId.new()

            val initialMessages = storage.createDialog(
                userId,
                dialogId,
                "state-0",
                listOf(
                    DialogMessage.Request(
                        role = DialogMessage.Request.Role.User,
                        content = "hello",
                    ),
                ),
            )
            assertEquals(
                listOf(
                    DialogMessage.Request(
                        role = DialogMessage.Request.Role.User,
                        content = "hello",
                    ),
                ),
                initialMessages.map(Timestamped<DialogMessage>::value),
            )

            val initialRecord = storage.readDialogRecords(userId).getValue(dialogId)
            assertEquals("state-0", initialRecord.state)
            assertEquals(
                DialogMessage.Request(
                    role = DialogMessage.Request.Role.User,
                    content = "hello",
                ),
                initialRecord.lastMessage?.value,
            )
            assertNull(storage.readDialogRecord(UserId.new(), dialogId))

            val assistant = DialogMessage.Assistant(
                parts = listOf(AssistantPart.Text("answer")),
            )
            val appendedAssistant = storage.appendMessage(dialogId, assistant)
            assertEquals(assistant, appendedAssistant.value)
            assertTrue(appendedAssistant.timestamp > initialMessages.last().timestamp)

            storage.updateDialog(
                dialogId,
                "state-1",
                DialogMessageUpdate(
                    timestamp = appendedAssistant.timestamp,
                    message = DialogMessage.Assistant(
                        parts = listOf(AssistantPart.Text("updated")),
                    ),
                ),
            )

            val updatedRecord = storage.readDialogRecord(userId, dialogId)
            assertEquals("state-1", updatedRecord?.state)
            assertEquals(
                listOf(
                    DialogMessage.Request(
                        role = DialogMessage.Request.Role.User,
                        content = "hello",
                    ),
                    DialogMessage.Assistant(
                        parts = listOf(AssistantPart.Text("updated")),
                    ),
                ),
                storage.readMessages(dialogId).map(Timestamped<DialogMessage>::value),
            )
        } finally {
            dbFile.delete()
        }
    }
}
