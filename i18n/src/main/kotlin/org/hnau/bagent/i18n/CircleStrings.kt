package org.hnau.bagent.i18n

import org.hnau.bagent.dto.markdown.MarkDown
import org.hnau.bagent.dto.memory.MemoryRecord
import org.hnau.bagent.dto.memory.MemoryRecordId
import org.hnau.bagent.dto.memory.MemoryRecords

data class CircleStrings(
    val prompt: PromptStrings,
    val memory: MemoryStrings,
    val finish: FinishStrings,
    val iterationLimitExceeded: (limit: Int) -> MarkDown,
)

data class PromptStrings(
    val generalTitle: String,
    val general: MarkDown,
    val memoryTitle: String,
    val finishTitle: String,
)

data class MemoryStrings(
    val instruction: MarkDown,
    val prompt: (old: MemoryRecords, new: MemoryRecords) -> MarkDown,
    val allRecordsWillBeMarkedRead: MarkDown,
    val tools: MemoryToolStrings,
    val review: MemoryReviewStrings,
    val recordNotFound: (id: MemoryRecordId) -> MarkDown,
    val substringNotFound: (id: MemoryRecordId, substring: String) -> MarkDown,
)

data class MemoryToolStrings(
    val addDescription: MarkDown,
    val replaceDescription: MarkDown,
    val deleteDescription: MarkDown,
    val addSuccess: MarkDown,
    val replaceSuccess: MarkDown,
    val deleteSuccess: MarkDown,
)

data class MemoryReviewStrings(
    val addedItem: (content: MemoryRecord) -> MarkDown,
    val changedItem: (id: MemoryRecordId, from: String, to: String) -> MarkDown,
    val deletedItem: (id: MemoryRecordId) -> MarkDown,
)

data class FinishStrings(
    val instruction: MarkDown,
    val toolDescription: MarkDown,
    val finished: MarkDown,
    val callAgain: MarkDown,
    val plainTextDoesNotEndCircle: MarkDown,
)
