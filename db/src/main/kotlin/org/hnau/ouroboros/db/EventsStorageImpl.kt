package org.hnau.ouroboros.db

import kotlinx.serialization.json.Json
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.Timestamped
import org.hnau.commons.kotlin.mapper.Mapper
import org.hnau.commons.kotlin.mapper.toMapper
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.db.utils.buildList
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.api.circle.Event
import org.hnau.ouroboros.processor.api.storage.EventsStorage

class EventsStorageImpl(
    private val dependencies: Dependencies,
) {

    private companion object {

        const val EventsTable = "events_queue"
        const val EventsUserIdColumn = "user_id"
        const val EventsTimestampColumn = "timestamp"
        const val EventsEventColumn = "event"

        val eventJsonMapper: Mapper<String, Event> = Json.toMapper(
            serializer = Event.serializer(),
        )
    }

    @Pipe(fromArguments = true)
    interface Dependencies {

        val dbAccessor: DBAccessor

        companion object
    }

    val api: EventsStorage = EventsStorage(
        read = { userId ->
            dependencies.dbAccessor.withConnection { connection ->
                connection
                    .prepareStatement(
                        """
                        SELECT $EventsTimestampColumn,
                               $EventsEventColumn
                        FROM $EventsTable
                        WHERE $EventsUserIdColumn = ?
                        ORDER BY $EventsTimestampColumn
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
                                        timestamp = getLong(EventsTimestampColumn)
                                            .let(DatabaseMappers.instant.direct),
                                        value = getString(EventsEventColumn)
                                            .let(eventJsonMapper.direct),
                                    )
                                }
                            }
                    }
            }
        },
        addToDB = { userId, event ->
            dependencies.dbAccessor.withConnection { connection ->
                connection
                    .prepareStatement(
                        """
                        INSERT INTO $EventsTable (
                            $EventsUserIdColumn,
                            $EventsTimestampColumn,
                            $EventsEventColumn
                        )
                        VALUES (?, ?, ?)
                        """.trimIndent()
                    )
                    .apply {
                        setString(1, userId.let(UserId.stringMapper.reverse))
                        setLong(2, event.timestamp.let(DatabaseMappers.instant.reverse))
                        setString(3, event.value.let(eventJsonMapper.reverse))
                    }
                    .use { statement -> statement.executeUpdate() }
            }
        },
        removeFromDB = { userId, timestamp ->
            dependencies.dbAccessor.withConnection { connection ->
                connection
                    .prepareStatement(
                        """
                        DELETE FROM $EventsTable
                        WHERE $EventsUserIdColumn = ?
                          AND $EventsTimestampColumn = ?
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