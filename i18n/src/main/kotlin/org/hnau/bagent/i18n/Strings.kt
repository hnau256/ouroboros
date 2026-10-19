package org.hnau.bagent.i18n

data class Strings(
    val llmNotConfigured: String = "LLM is not configured: connection settings are missing",
    val llmEmptyAnswer: String = "LLM returned an empty answer",
    val llmRequestFailed: (reason: String?) -> String = { reason -> "LLM request failed: $reason" },
    val toolsNotExecuted: String = "Tool execution failed",
)
