package org.hnau.bagent.processor.db.utils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.flywaydb.core.Flyway
import org.hnau.commons.gen.loggable.annotations.Loggable
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import kotlin.time.measureTimedValue

@Loggable
class DBAccessor private constructor(
    private val jdbcUrl: String,
) {

    suspend fun <T> withConnection(
        block: suspend (Connection) -> T,
    ): T = withContext(Dispatchers.IO) {
        DriverManager
            .getConnection(jdbcUrl)
            .use { connection -> block(connection) }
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

        logger.d { "Running database migrations..." }

        val (result, duration) = measureTimedValue {
            withContext(Dispatchers.IO) {
                flyWay.migrate()
            }
        }

        logger.i { "Database migrations complete. ${result.migrationsExecuted} migration(s) applied in $duration" }
    }

    companion object {

        suspend fun create(
            databaseFile: File,
        ): DBAccessor {
            val accessor = DBAccessor(
                jdbcUrl = "jdbc:sqlite:${databaseFile.path}",
            )
            accessor.migrate()
            return accessor
        }
    }
}
