package org.hnau.ouroboros.db

import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.ouroboros.db.utils.DBAccessor
import org.hnau.ouroboros.dto.user.UserId
import org.hnau.ouroboros.processor.api.storage.UsersStorage

private const val UsersTable = "users"
private const val UsersUserIdColumn = "user_id"

class UsersStorageImpl(
    private val dependencies: Dependencies,
) {

    @Pipe(fromArguments = true)
    interface Dependencies {

        val dbAccessor: DBAccessor

        companion object
    }

    val api: UsersStorage = UsersStorage(
        insert = { userId ->
            dependencies.dbAccessor.withConnection { connection ->
                connection
                    .prepareStatement(
                        """
                        INSERT INTO $UsersTable (
                            $UsersUserIdColumn
                        )
                        VALUES (?)
                        """.trimIndent()
                    )
                    .apply {
                        setString(1, userId.let(UserId.stringMapper.reverse))
                    }
                    .use { statement -> statement.executeUpdate() }
            }
        },
    )
}
