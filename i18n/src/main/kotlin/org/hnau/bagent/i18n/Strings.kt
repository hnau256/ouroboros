package org.hnau.bagent.i18n

data class Strings(
    val llmEmptyAnswer: String = "LLM returned an empty answer",
    val llmRequestFailed: (reason: String?) -> String = { reason -> "LLM request failed: $reason" },
)
