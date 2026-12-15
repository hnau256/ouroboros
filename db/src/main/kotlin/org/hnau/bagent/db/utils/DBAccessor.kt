package org.hnau.bagent.db.utils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.flywaydb.core.Flyway
import org.hnau.commons.gen.loggable.annotations.Loggable
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTimedValue

private const val RunningMigrationsMessage: String = "Running database migrations..."
private const val MigrationsCompleteMessage: String = "Database migrations complete."

@Loggable
class DBAccessor private constructor(
    private val jdbcUrl: String,
) {

    suspend fun <T> withConnection(
        block: suspend (Connection) -> T,
    ): T = withContext(Dispatchers.IO) {
        DriverManager
            .getConnection(jdbcUrl)
            .use { connection ->
                connection.applyPragmas()
                block(connection)
            }
    }

    private suspend fun configure() {
        withContext(Dispatchers.IO) {
            DriverManager
                .getConnection(jdbcUrl)
                .use { connection ->
                    connection.createStatement().use { statement ->
                        statement.execute("PRAGMA journal_mode = WAL")
                    }
                }
        }
    }

    private suspend fun migrate() {
        val flyWay = Flyway
            .configure()
            .dataSource(
                /* url = */ jdbcUrl,
                /* user = */ null,
                /* password = */ null,
            )
            .load()

        logger.d { RunningMigrationsMessage }

        val (result, duration) = measureTimedValue {
            withContext(Dispatchers.IO) {
                flyWay.migrate()
            }
        }

        logger.i {
            "$MigrationsCompleteMessage ${result.migrationsExecuted} migration(s) applied in $duration"
        }
    }

    companion object {

        private val BusyTimeout = 5.seconds

        suspend fun create(
            databaseFile: File,
        ): DBAccessor {
            val accessor = DBAccessor(
                jdbcUrl = "jdbc:sqlite:${databaseFile.path}",
            )
            accessor.configure()
            accessor.migrate()
            return accessor
        }

        private fun Connection.applyPragmas() {
            createStatement().use { statement ->
                statement.execute("PRAGMA foreign_keys = ON")
                statement.execute("PRAGMA busy_timeout = ${BusyTimeout.inWholeMilliseconds}")
            }
        }
    }
}
