package org.hnau.ouroboros.db.settings

import org.hnau.commons.gen.enumvalues.annotations.EnumValues

@EnumValues
internal enum class UserSettingsColumn(
    val columnName: String,
) {
    LLMConnectionConfig("llm_connection_config"),
    MainCircleUserPrompt("main_circle_user_prompt"),
    Memory("memory"),
    LastAsciiKey("last_ascii_key"),
}
