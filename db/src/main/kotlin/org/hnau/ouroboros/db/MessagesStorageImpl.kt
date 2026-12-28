package org.hnau.ouroboros.db

import kotlinx.serialization.json.Json
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Timestamped
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.toMapper
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.db.utils.buildList
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.api.message.MessageToUser
import org.hnau.ouroboros.processor.api.storage.MessagesStorage

class MessagesStorageImpl(
    private val dependencies: Dependencies,
) {

    private companion object {

        const val MessagesTable = "messages_to_user"
        const val MessagesUserIdColumn = "user_id"
        const val MessagesTimestampColumn = "timestamp"
        const val MessagesMessageColumn = "message"
        const val MessagesIsReadColumn = "is_read"

        val messageToUserJsonMapper: Mapper<String, MessageToUser> =
            Json.toMapper(MessageToUser.serializer())
    }

    @Pipe(fromArguments = true)
    interface Dependencies {

        val dbAccessor: DBAccessor

        companion object
    }

    val api: MessagesStorage = MessagesStorage(
        readUnread = { userId ->
            dependencies.dbAccessor.withConnection { connection ->
                connection
                    .prepareStatement(
                        """
                        SELECT $MessagesTimestampColumn,
                               $MessagesMessageColumn
                        FROM $MessagesTable
                        WHERE $MessagesUserIdColumn = ?
                          AND $MessagesIsReadColumn = 0
                        ORDER BY $MessagesTimestampColumn
                        """.trimIndent()
                    )
                    .apply {
                        setString(1, userId.let(UserId.stringMapper.reverse))
                    }
                    .use { statement ->
                        statement
                            .executeQuery()
                            .use { resultSet ->
                                buildList(resultSet = resultSet) {
                                    Timestamped(
                                        timestamp = getLong(MessagesTimestampColumn)
                                            .let(DatabaseMappers.instant.direct),
                                        value = getString(MessagesMessageColumn)
                                            .let(messageToUserJsonMapper.direct),
                                    )
                                }
                            }
                    }
            }
        },
        addToDB = { userId, message ->
            dependencies.dbAccessor.withConnection { connection ->
                connection
                    .prepareStatement(
                        """
                        INSERT INTO $MessagesTable (
                            $MessagesUserIdColumn,
                            $MessagesTimestampColumn,
                            $MessagesMessageColumn
                        )
                        VALUES (?, ?, ?)
                        """.trimIndent()
                    )
                    .apply {
                        setString(1, userId.let(UserId.stringMapper.reverse))
                        setLong(2, message.timestamp.let(DatabaseMappers.instant.reverse))
                        setString(3, message.value.let(messageToUserJsonMapper.reverse))
                    }
                    .use { statement -> statement.executeUpdate() }
            }
        },
        markAllAsReadInDB = { userId ->
            dependencies.dbAccessor.withConnection { connection ->
                connection
                    .prepareStatement(
                        """
                        UPDATE $MessagesTable
                        SET $MessagesIsReadColumn = 1
                        WHERE $MessagesUserIdColumn = ?
                          AND $MessagesIsReadColumn = 0
                        """.trimIndent()
                    )
                    .apply {
                        setString(1, userId.let(UserId.stringMapper.reverse))
                    }
                    .use { statement -> statement.executeUpdate() }
            }
        },
        markAsRead = { userId, timestamp ->
            dependencies.dbAccessor.withConnection { connection ->
                connection
                    .prepareStatement(
                        """
                        UPDATE $MessagesTable
                        SET $MessagesIsReadColumn = 1
                        WHERE $MessagesUserIdColumn = ?
                          AND $MessagesTimestampColumn = ?
                        """.trimIndent()
                    )
                    .apply {
                        setString(1, userId.let(UserId.stringMapper.reverse))
                        setLong(2, timestamp.let(DatabaseMappers.instant.reverse))
                    }
                    .use { statement -> statement.executeUpdate() }
            }
        },
    )
}
