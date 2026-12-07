package org.hnau.bagent.memory.impl

import org.hnau.bagent.db.utils.buildList
import org.hnau.bagent.db.utils.epochMicroseconds
import org.hnau.bagent.db.utils.instantFromEpochMicroseconds
import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.time.Timestamped
import org.hnau.bagent.memory.api.MemoryEdit
import org.hnau.bagent.memory.api.fold
import java.sql.Connection
import java.sql.PreparedStatement
import kotlin.time.Instant

private object MemoryDBConstants {

    const val RecordsTable = "memory_records"
    const val OwnerColumn = "owner"
    const val TimestampColumn = "timestamp"
    const val ContentColumn = "content"
    const val IsNewColumn = "is_new"
}

internal data class MemoryRow(
    val owner: String,
    val record: Timestamped<MarkDown>,
    val isNew: Boolean,
)

internal fun Connection.readMemoryRows(): List<MemoryRow> = prepareStatement(
    """
    SELECT ${MemoryDBConstants.OwnerColumn},
           ${MemoryDBConstants.TimestampColumn},
           ${MemoryDBConstants.ContentColumn},
           ${MemoryDBConstants.IsNewColumn}
    FROM ${MemoryDBConstants.RecordsTable}
    ORDER BY ${MemoryDBConstants.TimestampColumn}
    """.trimIndent()
)
    .use { statement ->
        statement
            .executeQuery()
            .use { resultSet ->
                buildList(resultSet = resultSet) {
                    MemoryRow(
                        owner = getString(MemoryDBConstants.OwnerColumn),
                        record = Timestamped(
                            timestamp = instantFromEpochMicroseconds(getLong(MemoryDBConstants.TimestampColumn)),
                            value = MarkDown(getString(MemoryDBConstants.ContentColumn)),
                        ),
                        isNew = getInt(MemoryDBConstants.IsNewColumn) != 0,
                    )
                }
            }
    }

internal fun Connection.insertMemoryRecord(
    owner: String,
    record: Timestamped<MarkDown>,
    freshness: MemoryEdit.Freshness,
) {
    prepareStatement(
        """
        INSERT INTO ${MemoryDBConstants.RecordsTable} (
            ${MemoryDBConstants.OwnerColumn},
            ${MemoryDBConstants.TimestampColumn},
            ${MemoryDBConstants.ContentColumn},
            ${MemoryDBConstants.IsNewColumn}
        )
        VALUES (?, ?, ?, ?)
        """.trimIndent()
    )
        .apply {
            setString(1, owner)
            setLong(2, record.timestamp.epochMicroseconds)
            setString(3, record.value.text)
            setInt(
                4,
                freshness.fold(
                    ifNew = { 1 },
                    ifOld = { 0 },
                ),
            )
        }
        .use(PreparedStatement::executeUpdate)
}

internal fun Connection.updateMemoryRecordContent(
    owner: String,
    timestamp: Instant,
    content: MarkDown,
) {
    prepareStatement(
        """
        UPDATE ${MemoryDBConstants.RecordsTable}
            SET ${MemoryDBConstants.ContentColumn} = ?
        WHERE ${MemoryDBConstants.OwnerColumn} = ?
          AND ${MemoryDBConstants.TimestampColumn} = ?
        """.trimIndent()
    )
        .apply {
            setString(1, content.text)
            setString(2, owner)
            setLong(3, timestamp.epochMicroseconds)
        }
        .use(PreparedStatement::executeUpdate)
}

internal fun Connection.deleteMemoryRecord(
    owner: String,
    timestamp: Instant,
) {
    prepareStatement(
        """
        DELETE FROM ${MemoryDBConstants.RecordsTable}
        WHERE ${MemoryDBConstants.OwnerColumn} = ?
          AND ${MemoryDBConstants.TimestampColumn} = ?
        """.trimIndent()
    )
        .apply {
            setString(1, owner)
            setLong(2, timestamp.epochMicroseconds)
        }
        .use(PreparedStatement::executeUpdate)
}

internal fun Connection.markMemoryRecordOld(
    owner: String,
    timestamp: Instant,
) {
    prepareStatement(
        """
        UPDATE ${MemoryDBConstants.RecordsTable}
            SET ${MemoryDBConstants.IsNewColumn} = 0
        WHERE ${MemoryDBConstants.OwnerColumn} = ?
          AND ${MemoryDBConstants.TimestampColumn} = ?
        """.trimIndent()
    )
        .apply {
            setString(1, owner)
            setLong(2, timestamp.epochMicroseconds)
        }
        .use(PreparedStatement::executeUpdate)
}
