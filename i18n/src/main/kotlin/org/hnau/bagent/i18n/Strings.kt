package org.hnau.bagent.i18n

import org.hnau.bagent.processor.UsersProcessor

data class Strings(
    val processor: UsersProcessor.Strings = UsersProcessor.Strings(
        llmNotConfigured = "LLM is not configured: connection settings are missing",
        mainCircleSystemPrompt = "You are BAgent, a personal assistant. Greet the user briefly and ask how you can help.",
        mainCircleMemory = { old, new ->
            buildString {
                appendLine("Memory:")
                old.forEach { record -> appendLine("- [${record.timestamp}] ${record.value.text}") }
                appendLine()
                appendLine("New records:")
                new.forEach { record -> appendLine("- [${record.timestamp}] ${record.value.text}") }
            }
        },
    ),
)
