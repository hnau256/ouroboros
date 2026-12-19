package org.hnau.ouroboros.db

internal object AuthDBConstants {

    const val PasswordCredentialsTable = "password_credentials"
    const val LoginColumn = "login"
    const val PasswordHashColumn = "password_hash"

    const val SessionsTable = "sessions"
    const val IdHashColumn = "id_hash"
    const val UpdatedAtColumn = "updated_at"

    const val UserIdColumn = "user_id"
}
