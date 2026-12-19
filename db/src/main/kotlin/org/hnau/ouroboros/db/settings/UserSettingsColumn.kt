package org.hnau.ouroboros.db.settings

import org.hnau.commons.gen.enumvalues.annotations.EnumValues

@EnumValues
internal enum class UserSettingsColumn(
    val columnName: String,
) {
    LLMConnectionConfig("llm_connection_config"),
    Memory("memory"),
    LastReadMessageTimestamp("last_read_message_timestamp"),
}
