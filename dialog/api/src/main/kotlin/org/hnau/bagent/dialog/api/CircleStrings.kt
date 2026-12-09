package org.hnau.bagent.dialog.api

import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.time.Timestamped

data class CircleStrings(
    val prompt: PromptStrings,
    val memory: MemoryStrings,
    val finish: FinishStrings,
)

data class PromptStrings(
    val system: MarkDown,
    val instruction: MarkDown,
    val llmNotConfigured: MarkDown,
    val memory: (old: List<IndexedValue<Timestamped<MarkDown>>>, new: List<IndexedValue<Timestamped<MarkDown>>>) -> MarkDown,
    val plainTextDoesNotEndCircle: MarkDown,
)

data class MemoryStrings(
    val tools: MemoryToolStrings,
    val review: MemoryReviewStrings,
)

data class MemoryToolStrings(
    val addDescription: MarkDown,
    val replaceDescription: MarkDown,
    val deleteDescription: MarkDown,
    val addSuccess: (index: Int) -> MarkDown,
    val replaceSuccess: (index: Int) -> MarkDown,
    val deleteSuccess: (index: Int) -> MarkDown,
    val recordNotFound: (index: Int) -> MarkDown,
    val recordAlreadyDeleted: (index: Int) -> MarkDown,
)

data class MemoryReviewStrings(
    val header: MarkDown,
    val deletedHeader: MarkDown,
    val addedHeader: MarkDown,
    val changedHeader: MarkDown,
    val deletedItem: (index: Int) -> MarkDown,
    val addedItem: (index: Int, content: MarkDown) -> MarkDown,
    val changedItem: (index: Int, content: MarkDown) -> MarkDown,
    val newRecordsWillBeMarkedRead: MarkDown,
)

data class FinishStrings(
    val toolDescription: MarkDown,
    val handledByRuntime: MarkDown,
    val mustBeAlone: MarkDown,
    val callAgain: MarkDown,
)
