package org.hnau.ouroboros.dialog.impl

import arrow.core.toNonEmptyListOrThrow
import org.hnau.commons.kotlin.Timestamped
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.dialog.api.DialogId
import org.hnau.ouroboros.dialog.api.DialogJson
import org.hnau.ouroboros.dialog.api.message.DialogMessage
import org.hnau.ouroboros.dialog.api.storage.DialogMessageUpdate
import org.hnau.ouroboros.dialog.api.storage.DialogRecord
import org.hnau.ouroboros.dialog.api.storage.DialogState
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

    private object Tables {

        const val Dialogs = "dialogs"
        const val Messages = "dialog_messages"
    }

    private object Columns {

        const val DialogId = "id"
        const val DialogUserId = "user_id"
        const val DialogState = "state"

        const val MessageDialogId = "dialog_id"
        const val MessageTimestamp = "ts"
        const val MessageContent = "message"
    }

    val api: DialogStorage = DialogStorage(
        readDialogRecords = { userId ->
            dbAccessor.withConnection { connection ->
                connection
                    .prepareStatement(
                        """
                        SELECT d.${Columns.DialogId},
                               d.${Columns.DialogState},
                               m.${Columns.MessageTimestamp},
                               m.${Columns.MessageContent}
                        FROM ${Tables.Dialogs} d
                        JOIN ${Tables.Messages} m
                          ON m.${Columns.MessageDialogId} = d.${Columns.DialogId}
                         AND m.${Columns.MessageTimestamp} = (
                             SELECT MAX(m2.${Columns.MessageTimestamp})
                             FROM ${Tables.Messages} m2
                             WHERE m2.${Columns.MessageDialogId} = d.${Columns.DialogId}
                         )
                        WHERE d.${Columns.DialogUserId} = ?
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
        },
        readDialogRecord = { userId, dialogId ->
            dbAccessor.withConnection { connection ->
                connection
                    .prepareStatement(
                        """
                        SELECT d.${Columns.DialogId},
                               d.${Columns.DialogState},
                               m.${Columns.MessageTimestamp},
                               m.${Columns.MessageContent}
                        FROM ${Tables.Dialogs} d
                        JOIN ${Tables.Messages} m
                          ON m.${Columns.MessageDialogId} = d.${Columns.DialogId}
                         AND m.${Columns.MessageTimestamp} = (
                             SELECT MAX(m2.${Columns.MessageTimestamp})
                             FROM ${Tables.Messages} m2
                             WHERE m2.${Columns.MessageDialogId} = d.${Columns.DialogId}
                         )
                        WHERE d.${Columns.DialogUserId} = ?
                          AND d.${Columns.DialogId} = ?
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
        },
        readMessages = { dialogId ->
            dbAccessor.withConnection { connection ->
                connection
                    .prepareStatement(
                        """
                        SELECT ${Columns.MessageTimestamp},
                               ${Columns.MessageContent}
                        FROM ${Tables.Messages}
                        WHERE ${Columns.MessageDialogId} = ?
                        ORDER BY ${Columns.MessageTimestamp}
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
        },
        createDialog = { userId, dialogId, state, initialMessages ->
            val timestampedMessages = initialMessages
                .fold(
                    initial = emptyList<Timestamped<DialogMessage>>(),
                ) { messages, message ->
                    val lastTimestamp = messages.lastOrNull()?.timestamp
                    val timestamp = nextTimestamp(lastTimestamp)
                    messages + Timestamped(
                        timestamp = timestamp,
                        value = message,
                    )
                }
                .toNonEmptyListOrThrow()
            dbAccessor.withConnection { connection ->
                connection.inTransaction {
                    prepareStatement(
                        """
                        INSERT INTO ${Tables.Dialogs} (
                            ${Columns.DialogId},
                            ${Columns.DialogUserId},
                            ${Columns.DialogState}
                        )
                        VALUES (?, ?, ?)
                        """.trimIndent()
                    )
                        .apply {
                            setString(1, dialogId.let(DialogId.stringMapper.reverse))
                            setString(2, userId.let(UserId.stringMapper.reverse))
                            setString(3, state.raw.toString())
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
            timestampedMessages
        },
        appendMessage = { dialogId, message ->
            dbAccessor.withConnection { connection ->
                connection.inTransaction {
                    val lastTimestamp = prepareStatement(
                        """
                        SELECT MAX(${Columns.MessageTimestamp})
                        FROM ${Tables.Messages}
                        WHERE ${Columns.MessageDialogId} = ?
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
        },
        updateDialog = { dialogId, state, messageUpdate ->
            dbAccessor.withConnection { connection ->
                connection.inTransaction {
                    prepareStatement(
                        """
                        UPDATE ${Tables.Dialogs}
                        SET ${Columns.DialogState} = ?
                        WHERE ${Columns.DialogId} = ?
                        """.trimIndent()
                    )
                        .apply {
                            setString(1, state.raw.toString())
                            setString(2, dialogId.let(DialogId.stringMapper.reverse))
                        }
                        .use(PreparedStatement::executeUpdate)

                    if (messageUpdate != null) {
                        prepareStatement(
                            """
                            UPDATE ${Tables.Messages}
                            SET ${Columns.MessageContent} = ?
                            WHERE ${Columns.MessageDialogId} = ?
                              AND ${Columns.MessageTimestamp} = ?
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
        },
    )

    private fun Connection.insertMessage(
        dialogId: DialogId,
        message: Timestamped<DialogMessage>,
    ) {
        prepareStatement(
            """
            INSERT INTO ${Tables.Messages} (
                ${Columns.MessageDialogId},
                ${Columns.MessageTimestamp},
                ${Columns.MessageContent}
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
        val dialogId = DialogId.stringMapper.direct(getString(Columns.DialogId))
        val state = DialogState(
            raw = DialogJson.parseToJsonElement(getString(Columns.DialogState)),
        )
        val lastMessage = Timestamped(
            timestamp = Instant.fromEpochMilliseconds(getLong(Columns.MessageTimestamp)),
            value = DialogJson.decodeFromString(
                DialogMessage.serializer(),
                getString(Columns.MessageContent),
            ),
        )
        return dialogId to DialogRecord(
            state = state,
            lastMessage = lastMessage,
        )
    }

    private fun ResultSet.readTimestampedMessage(): Timestamped<DialogMessage> = Timestamped(
        timestamp = Instant.fromEpochMilliseconds(getLong(Columns.MessageTimestamp)),
        value = DialogJson.decodeFromString(
            DialogMessage.serializer(),
            getString(Columns.MessageContent),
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
