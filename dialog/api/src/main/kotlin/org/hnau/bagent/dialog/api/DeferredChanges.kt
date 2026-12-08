package org.hnau.bagent.dialog.api

import org.hnau.bagent.dto.markdown.MarkDown

/**
 * Deferred changes that can be reviewed before being applied.
 *
 * [getNotReviewedUpdates] returns a summary of changes that the model has not seen yet,
 * or null when there is nothing to review. Calling it when a review is needed marks the
 * current changes as reviewed, so a repeated call returns null until they change again.
 *
 * [applyUpdates] applies all accumulated changes.
 */
interface DeferredChanges {

    fun getNotReviewedUpdates(): MarkDown?

    suspend fun applyUpdates()
}
