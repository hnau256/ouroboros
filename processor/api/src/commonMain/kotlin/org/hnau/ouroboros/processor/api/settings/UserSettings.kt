package org.hnau.ouroboros.processor.api.settings

import org.hnau.ouroboros.dto.llm.LLMConnectionConfig
import org.hnau.ouroboros.processor.api.user.UserPrompt

data class UserSettings(
    val llmConnectionConfig: UserSetting<LLMConnectionConfig?>,
    val mainCircleUserPrompt: UserSetting<UserPrompt?>,
)
