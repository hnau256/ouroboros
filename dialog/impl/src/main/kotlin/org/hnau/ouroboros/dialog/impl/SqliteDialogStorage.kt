package org.hnau.ouroboros.dialog.impl

import org.hnau.commons.kotlin.Timestamped
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.dialog.api.DialogId
import org.hnau.ouroboros.dialog.api.DialogJson
import org.hnau.ouroboros.dialog.api.message.DialogMessage
import org.hnau.ouroboros.dialog.api.storage.DialogMessageUpdate
import org.hnau.ouroboros.dialog.api.storage.DialogRecord
import org.hnau.ouroboros.dialog.api.storage.DialogStorage
import org.hnau.ouroboros.dto.user.UserId
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class SqliteDialogStorage(
    private val dbAccessor: DBAccessor,
    private val clock: Clock,
) {

    private object Columns {

        const val DialogsTable = "dialogs"
        const val DialogIdColumn = "id"
        const val DialogUserIdColumn = "user_id"
        const val DialogStateColumn = "state"

        const val MessagesTable = "dialog_messages"
        const val MessageDialogIdColumn = "dialog_id"
        const val MessageTimestampColumn = "ts"
        const val MessageContentColumn = "message"
    }

    val api: DialogStorage = DialogStorage(
        readDialogRecords = ::readDialogRecords,
        readDialogRecord = ::readDialogRecord,
        readMessages = ::readMessages,
        createDialog = ::createDialog,
        appendMessage = ::appendMessage,
        updateDialog = ::updateDialog,
    )

    private suspend fun readDialogRecords(
        userId: UserId,
    ): Map<DialogId, DialogRecord> = dbAccessor.withConnection { connection ->
        connection
            .prepareStatement(
                """
                SELECT d.${Columns.DialogIdColumn},
                       d.${Columns.DialogStateColumn},
                       m.${Columns.MessageTimestampColumn},
                       m.${Columns.MessageContentColumn}
                FROM ${Columns.DialogsTable} d
                LEFT JOIN ${Columns.MessagesTable} m
                  ON m.${Columns.MessageDialogIdColumn} = d.${Columns.DialogIdColumn}
                 AND m.${Columns.MessageTimestampColumn} = (
                     SELECT MAX(m2.${Columns.MessageTimestampColumn})
                     FROM ${Columns.MessagesTable} m2
                     WHERE m2.${Columns.MessageDialogIdColumn} = d.${Columns.DialogIdColumn}
                 )
                WHERE d.${Columns.DialogUserIdColumn} = ?
                """.trimIndent()
            )
            .apply {
                setString(1, userId.let(UserId.stringMapper.reverse))
            }
            .use { statement ->
                statement
                    .executeQuery()
                    .use { resultSet ->
                        resultSet
                            .readList { readDialogRecordRow() }
                            .associate { (dialogId, record) -> dialogId to record }
                    }
            }
    }

    private suspend fun readDialogRecord(
        userId: UserId,
        dialogId: DialogId,
    ): DialogRecord? = dbAccessor.withConnection { connection ->
        connection
            .prepareStatement(
                """
                SELECT d.${Columns.DialogIdColumn},
                       d.${Columns.DialogStateColumn},
                       m.${Columns.MessageTimestampColumn},
                       m.${Columns.MessageContentColumn}
                FROM ${Columns.DialogsTable} d
                LEFT JOIN ${Columns.MessagesTable} m
                  ON m.${Columns.MessageDialogIdColumn} = d.${Columns.DialogIdColumn}
                 AND m.${Columns.MessageTimestampColumn} = (
                     SELECT MAX(m2.${Columns.MessageTimestampColumn})
                     FROM ${Columns.MessagesTable} m2
                     WHERE m2.${Columns.MessageDialogIdColumn} = d.${Columns.DialogIdColumn}
                 )
                WHERE d.${Columns.DialogUserIdColumn} = ?
                  AND d.${Columns.DialogIdColumn} = ?
                """.trimIndent()
            )
            .apply {
                setString(1, userId.let(UserId.stringMapper.reverse))
                setString(2, dialogId.let(DialogId.stringMapper.reverse))
            }
            .use { statement ->
                statement
                    .executeQuery()
                    .use { resultSet ->
                        resultSet
                            .readList { readDialogRecordRow() }
                            .firstOrNull()
                            ?.let { (_, record) -> record }
                    }
            }
    }

    private suspend fun readMessages(
        dialogId: DialogId,
    ): List<Timestamped<DialogMessage>> = dbAccessor.withConnection { connection ->
        connection
            .prepareStatement(
                """
                SELECT ${Columns.MessageTimestampColumn},
                       ${Columns.MessageContentColumn}
                FROM ${Columns.MessagesTable}
                WHERE ${Columns.MessageDialogIdColumn} = ?
                ORDER BY ${Columns.MessageTimestampColumn}
                """.trimIndent()
            )
            .apply {
                setString(1, dialogId.let(DialogId.stringMapper.reverse))
            }
            .use { statement ->
                statement
                    .executeQuery()
                    .use { resultSet ->
                        resultSet.readList {
                            readTimestampedMessage()
                        }
                    }
            }
    }

    private suspend fun createDialog(
        userId: UserId,
        dialogId: DialogId,
        state: String,
        initialMessages: List<DialogMessage>,
    ): List<Timestamped<DialogMessage>> {
        val timestampedMessages = initialMessages.fold(
            initial = emptyList<Timestamped<DialogMessage>>(),
        ) { messages, message ->
            val lastTimestamp = messages.lastOrNull()?.timestamp
            val timestamp = nextTimestamp(lastTimestamp)
            messages + Timestamped(
                timestamp = timestamp,
                value = message,
            )
        }
        dbAccessor.withConnection { connection ->
            connection.inTransaction {
                prepareStatement(
                    """
                    INSERT INTO ${Columns.DialogsTable} (
                        ${Columns.DialogIdColumn},
                        ${Columns.DialogUserIdColumn},
                        ${Columns.DialogStateColumn}
                    )
                    VALUES (?, ?, ?)
                    """.trimIndent()
                )
                    .apply {
                        setString(1, dialogId.let(DialogId.stringMapper.reverse))
                        setString(2, userId.let(UserId.stringMapper.reverse))
                        setString(3, state)
                    }
                    .use(PreparedStatement::executeUpdate)

                timestampedMessages.forEach { message ->
                    insertMessage(
                        dialogId = dialogId,
                        message = message,
                    )
                }
            }
        }
        return timestampedMessages
    }

    private suspend fun appendMessage(
        dialogId: DialogId,
        message: DialogMessage,
    ): Timestamped<DialogMessage> = dbAccessor.withConnection { connection ->
        connection.inTransaction {
            val lastTimestamp = prepareStatement(
                """
                SELECT MAX(${Columns.MessageTimestampColumn})
                FROM ${Columns.MessagesTable}
                WHERE ${Columns.MessageDialogIdColumn} = ?
                """.trimIndent()
            )
                .apply {
                    setString(1, dialogId.let(DialogId.stringMapper.reverse))
                }
                .use { statement ->
                    statement
                        .executeQuery()
                        .use { resultSet ->
                            resultSet.next()
                            resultSet.getLong(1)
                                .takeUnless { resultSet.wasNull() }
                                ?.let(Instant::fromEpochMilliseconds)
                        }
                }
            val timestamped = Timestamped(
                timestamp = nextTimestamp(lastTimestamp),
                value = message,
            )
            insertMessage(
                dialogId = dialogId,
                message = timestamped,
            )
            timestamped
        }
    }

    private suspend fun updateDialog(
        dialogId: DialogId,
        state: String,
        messageUpdate: DialogMessageUpdate?,
    ) {
        dbAccessor.withConnection { connection ->
            connection.inTransaction {
                prepareStatement(
                    """
                    UPDATE ${Columns.DialogsTable}
                    SET ${Columns.DialogStateColumn} = ?
                    WHERE ${Columns.DialogIdColumn} = ?
                    """.trimIndent()
                )
                    .apply {
                        setString(1, state)
                        setString(2, dialogId.let(DialogId.stringMapper.reverse))
                    }
                    .use(PreparedStatement::executeUpdate)

                if (messageUpdate != null) {
                    prepareStatement(
                        """
                        UPDATE ${Columns.MessagesTable}
                        SET ${Columns.MessageContentColumn} = ?
                        WHERE ${Columns.MessageDialogIdColumn} = ?
                          AND ${Columns.MessageTimestampColumn} = ?
                        """.trimIndent()
                    )
                        .apply {
                            setString(
                                1,
                                DialogJson.encodeToString(
                                    DialogMessage.serializer(),
                                    messageUpdate.message,
                                ),
                            )
                            setString(2, dialogId.let(DialogId.stringMapper.reverse))
                            setLong(3, messageUpdate.timestamp.toEpochMilliseconds())
                        }
                        .use(PreparedStatement::executeUpdate)
                }
            }
        }
    }

    private fun Connection.insertMessage(
        dialogId: DialogId,
        message: Timestamped<DialogMessage>,
    ) {
        prepareStatement(
            """
            INSERT INTO ${Columns.MessagesTable} (
                ${Columns.MessageDialogIdColumn},
                ${Columns.MessageTimestampColumn},
                ${Columns.MessageContentColumn}
            )
            VALUES (?, ?, ?)
            """.trimIndent()
        )
            .apply {
                setString(1, dialogId.let(DialogId.stringMapper.reverse))
                setLong(2, message.timestamp.toEpochMilliseconds())
                setString(
                    3,
                    DialogJson.encodeToString(
                        DialogMessage.serializer(),
                        message.value,
                    ),
                )
            }
            .use(PreparedStatement::executeUpdate)
    }

    private fun ResultSet.readDialogRecordRow(): Pair<DialogId, DialogRecord> {
        val dialogId = DialogId.stringMapper.direct(getString(Columns.DialogIdColumn))
        val state = getString(Columns.DialogStateColumn)
        val timestamp = getLong(Columns.MessageTimestampColumn)
            .takeUnless { wasNull() }
            ?.let(Instant::fromEpochMilliseconds)
        val messageContent = getString(Columns.MessageContentColumn)
        val lastMessage = timestamp
            ?.let { timestamp ->
                messageContent?.let { messageContent ->
                    Timestamped(
                        timestamp = timestamp,
                        value = DialogJson.decodeFromString(
                            DialogMessage.serializer(),
                            messageContent,
                        ),
                    )
                }
            }
        return dialogId to DialogRecord(
            state = state,
            lastMessage = lastMessage,
        )
    }

    private fun ResultSet.readTimestampedMessage(): Timestamped<DialogMessage> = Timestamped(
        timestamp = Instant.fromEpochMilliseconds(getLong(Columns.MessageTimestampColumn)),
        value = DialogJson.decodeFromString(
            DialogMessage.serializer(),
            getString(Columns.MessageContentColumn),
        ),
    )

    private fun nextTimestamp(
        lastTimestamp: Instant?,
    ): Instant {
        val now = Instant.fromEpochMilliseconds(
            clock.now().toEpochMilliseconds(),
        )
        if (lastTimestamp == null) {
            return now
        }
        val minimum = lastTimestamp + MinTimestampStep
        if (minimum > now) {
            return minimum
        }
        return now
    }

    private companion object {

        val MinTimestampStep = 1.milliseconds
    }
}

private inline fun <R> ResultSet.readList(
    crossinline buildItem: ResultSet.() -> R,
): List<R> = buildList {
    while (next()) {
        add(buildItem())
    }
}

private inline fun <T> Connection.inTransaction(
    block: Connection.() -> T,
): T {
    val previousAutoCommit = autoCommit
    autoCommit = false
    try {
        val result = block()
        commit()
        return result
    } catch (error: Throwable) {
        rollback()
        throw error
    } finally {
        autoCommit = previousAutoCommit
    }
}
