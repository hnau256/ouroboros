package org.hnau.bagent.processor.changes

import arrow.core.Either
import org.hnau.bagent.dto.markdown.MarkDown

interface DeferredChanges {

    fun getNotReviewedUpdatesAndMarkThemAsReviewed(): MarkDown?

    suspend fun applyUpdates(): Either<MarkDown, Unit>
}
