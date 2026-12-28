package org.hnau.ouroboros.processor.impl.changes

import arrow.core.Either
import org.hnau.ouroboros.dto.markdown.MarkDown

internal interface DeferredChanges {

    fun getNotReviewedUpdatesAndMarkThemAsReviewed(): MarkDown?

    suspend fun applyUpdates(): Either<MarkDown, Unit>
}
