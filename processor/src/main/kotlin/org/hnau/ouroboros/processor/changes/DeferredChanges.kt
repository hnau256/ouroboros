package org.hnau.ouroboros.processor.changes

import arrow.core.Either
import org.hnau.ouroboros.dto.markdown.MarkDown

interface DeferredChanges {

    fun getNotReviewedUpdatesAndMarkThemAsReviewed(): MarkDown?

    suspend fun applyUpdates(): Either<MarkDown, Unit>
}
