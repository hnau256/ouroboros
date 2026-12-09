package org.hnau.bagent.db.settings

import org.hnau.commons.gen.enumvalues.annotations.EnumValues

@EnumValues
enum class UserSettingsColumn(
    val columnName: String,
) {
    LLMConnectionConfig("llm_connection_config"),
    Memory("memory"),
}
