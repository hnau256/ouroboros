package org.hnau.bagent.i18n

import org.hnau.bagent.dialog.api.CircleStrings
import org.hnau.bagent.dialog.api.FinishStrings
import org.hnau.bagent.dialog.api.MemoryReviewStrings
import org.hnau.bagent.dialog.api.MemoryStrings
import org.hnau.bagent.dialog.api.MemoryToolStrings
import org.hnau.bagent.dialog.api.PromptStrings
import org.hnau.bagent.dto.markdown.MarkDown

data class Strings(
    val processor: CircleStrings = CircleStrings(
        prompt = PromptStrings(
            system = MarkDown(
                "You are BAgent, a personal assistant. " +
                    "Your memory is your working notes: keep whatever you need to do your job and to not forget unfinished work; " +
                    "remove anything that is no longer useful. Never lose unfinished work just to keep memory short."
            ),
            instruction = MarkDown(
                "Process the new events. " +
                    "You can update memory with memory_add, memory_replace and memory_delete tools. " +
                    "When you are done, call the finish tool. Plain text does not end the circle."
            ),
            llmNotConfigured = MarkDown("LLM is not configured: connection settings are missing"),
            memory = { old, new ->
                MarkDown(
                    buildString {
                        appendLine("Memory:")
                        old.forEach { record -> appendLine("${record.index}. ${record.value.value.text}") }
                        appendLine()
                        appendLine("New events:")
                        new.forEach { record -> appendLine("${record.index}. ${record.value.value.text}") }
                    }
                )
            },
            plainTextDoesNotEndCircle = MarkDown(
                "You must call the finish tool when you are done. Plain text does not end the circle."
            ),
        ),
        memory = MemoryStrings(
            tools = MemoryToolStrings(
                addDescription = MarkDown("Add a new memory record. Returns the index of the added record."),
                replaceDescription = MarkDown("Replace the content of an existing memory record identified by its index."),
                deleteDescription = MarkDown("Delete an existing memory record identified by its index."),
                addSuccess = { index -> MarkDown("Memory record added with index $index.") },
                replaceSuccess = { index -> MarkDown("Memory record $index replaced.") },
                deleteSuccess = { index -> MarkDown("Memory record $index deleted.") },
                recordNotFound = { index -> MarkDown("Memory record with index $index is not found.") },
                recordAlreadyDeleted = { index -> MarkDown("Memory record with index $index has already been deleted.") },
            ),
            review = MemoryReviewStrings(
                header = MarkDown("Pending memory changes:"),
                deletedHeader = MarkDown("Deleted records:"),
                addedHeader = MarkDown("Added records:"),
                changedHeader = MarkDown("Changed records:"),
                deletedItem = { index -> MarkDown("- $index") },
                addedItem = { index, content -> MarkDown("- $index: ${content.text}") },
                changedItem = { index, content -> MarkDown("- $index: ${content.text}") },
                newRecordsWillBeMarkedRead = MarkDown(
                    "New event records of this circle will be marked as read on commit."
                ),
            ),
        ),
        finish = FinishStrings(
            toolDescription = MarkDown(
                "Finish the current circle. " +
                    "If there are memory changes that have not been reviewed yet, " +
                    "returns a summary and requires a second finish call to confirm."
            ),
            handledByRuntime = MarkDown("The finish tool is handled by the runtime."),
            mustBeAlone = MarkDown("The finish tool must be the only tool call in a message."),
            callAgain = MarkDown("Call finish again to confirm, or continue working."),
        ),
    ),
)
