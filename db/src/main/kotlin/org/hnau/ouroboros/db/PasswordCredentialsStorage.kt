package org.hnau.ouroboros.db

import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.dto.user.UserId
import java.sql.Connection

class PasswordCredentialsStorage(
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val dbAccessor: DBAccessor
    }

    data class Credentials(
        val userId: UserId,
        val passwordHash: String,
    )

    suspend fun find(
        login: String,
    ): Credentials? = dependencies
        .dbAccessor
        .withConnection { connection ->
            connection.findCredentials(
                login = login,
            )
        }

    private fun Connection.findCredentials(
        login: String,
    ): Credentials? = prepareStatement(
        """
        SELECT ${AuthDBConstants.UserIdColumn},
               ${AuthDBConstants.PasswordHashColumn}
        FROM ${AuthDBConstants.PasswordCredentialsTable}
        WHERE ${AuthDBConstants.LoginColumn} = ?
        """.trimIndent()
    )
        .apply {
            setString(1, login)
        }
        .use { statement ->
            statement
                .executeQuery()
                .use { resultSet ->
                    resultSet
                        .takeIf { it.next() }
                        ?.let {
                            Credentials(
                                userId = resultSet
                                    .getString(AuthDBConstants.UserIdColumn)
                                    .let(UserId.stringMapper.direct),
                                passwordHash = resultSet.getString(AuthDBConstants.PasswordHashColumn),
                            )
                        }
                }
        }
}
