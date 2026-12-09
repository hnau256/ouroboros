package org.hnau.bagent.db.settings

internal enum class UserSettingsColumn(
    val columnName: String,
) {
    LLMConnectionConfig("llm_connection_config"),
    Memory("memory"),
}
