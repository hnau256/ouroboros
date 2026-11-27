package org.hnau.bagent.db

internal object AuthDBConstants {

    const val PasswordCredentialsTable = "password_credentials"
    const val LoginColumn = "login"
    const val PasswordHashColumn = "password_hash"

    const val InstallationsTable = "installations"
    const val IdHashColumn = "id_hash"
    const val SkeletonColumn = "skeleton"
    const val UpdatedAtColumn = "updated_at"

    const val UserIdColumn = "user_id"
}
