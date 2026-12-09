package org.hnau.bagent.i18n

import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.markDown

data class Strings(
    val circle: CircleStrings = CircleStrings(
        prompt = PromptStrings(
            generalTitle = "General",
            general = MarkDown(
                "You are BAgent, a personal assistant. " +
                        "Process the new events."
            ),
            memoryTitle = "Memory records",
            finishTitle = "Finish",
        ),
        iterationLimitExceeded = { limit ->
            MarkDown("Circle iteration limit ($limit) exceeded")
        },
        memory = MemoryStrings(
            instruction = MarkDown(
                "Your memory is your working notes: keep whatever you need to do your job and to not forget unfinished work; " +
                        "remove anything that is no longer useful. Never lose unfinished work just to keep memory short. " +
                        "You can update memory with memory_add, memory_replace and memory_delete tools."
            ),
            prompt = { old, new ->
                MarkDown(
                    buildString {
                        old.forEach { record ->
                            appendLine("${record.key.markDown.text} ${record.value.content}")
                        }
                        appendLine()
                        appendLine("New events:")
                        new.forEach { record ->
                            appendLine("${record.key.markDown.text} ${record.value.content}")
                        }
                    }
                )
            },
            allRecordsWillBeMarkedRead = MarkDown("All records of this circle will be marked as read on commit."),
            tools = MemoryToolStrings(
                addDescription = MarkDown("Add a new memory record. Returns the id of the added record."),
                replaceDescription = MarkDown("Replace the content of an existing memory record identified by its id."),
                deleteDescription = MarkDown("Delete an existing memory record identified by its id."),
                addSuccess = MarkDown("Memory record added."),
                replaceSuccess = MarkDown("Memory record replaced."),
                deleteSuccess = MarkDown("Memory record deleted."),
            ),
            review = MemoryReviewStrings(
                addedItem = { content -> MarkDown("- added: ${content.content}") },
                changedItem = { id, from, to -> MarkDown("- changed ${id.markDown.text}: $from -> $to") },
                deletedItem = { id -> MarkDown("- deleted ${id.markDown.text}") },
            ),
            recordNotFound = { id -> MarkDown("Memory record ${id.markDown.text} is not found.") },
            substringNotFound = { id, substring ->
                MarkDown("Substring \"$substring\" is not found in memory record ${id.markDown.text}.")
            },
        ),
        finish = FinishStrings(
            instruction = MarkDown(
                "When you are done, call the finish tool. " +
                        "Plain text does not end the circle."
            ),
            toolDescription = MarkDown(
                "Finish the current circle. " +
                        "If there are memory changes that have not been reviewed yet, " +
                        "returns a summary and requires a second finish call to confirm."
            ),
            finished = MarkDown("The circle is finished."),
            callAgain = MarkDown("Call finish again to confirm, or continue working."),
            plainTextDoesNotEndCircle = MarkDown(
                "You must call the finish tool when you are done. Plain text does not end the circle."
            ),
        ),
    ),
)
