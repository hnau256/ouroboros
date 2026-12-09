package org.hnau.bagent.dialog.api

import org.hnau.bagent.dto.markdown.MarkDown

interface DeferredChanges {

    fun getNotReviewedUpdates(): MarkDown?

    suspend fun applyUpdates()
}
