package org.hnau.bagent.db

internal object AuthDBConstants {

    const val PasswordCredentialsTable = "password_credentials"
    const val LoginColumn = "login"
    const val PasswordHashColumn = "password_hash"

    const val SessionsTable = "sessions"
    const val TokenHashColumn = "token_hash"
    const val CreatedAtColumn = "created_at"

    const val UserIdColumn = "user_id"
}
