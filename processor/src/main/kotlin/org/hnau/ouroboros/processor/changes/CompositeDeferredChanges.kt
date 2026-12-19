package org.hnau.ouroboros.processor.changes

import arrow.core.Either
import arrow.core.raise.context.bind
import arrow.core.raise.either
import arrow.core.toNonEmptyListOrNull
import org.hnau.ouroboros.dto.markdown.MarkDown
import org.hnau.commons.kotlin.KeyValue

internal class CompositeDeferredChanges(
    private val parts: List<KeyValue<String, DeferredChanges>>,
) : DeferredChanges {

    override fun getNotReviewedUpdatesAndMarkThemAsReviewed(): MarkDown? = parts
        .mapNotNull { (val title = key, val part = value) ->
            part
                .getNotReviewedUpdatesAndMarkThemAsReviewed()
                ?.let { notReviewedUpdates ->
                    KeyValue(
                        key = title,
                        value = notReviewedUpdates
                    )
                }
        }
        .toNonEmptyListOrNull()
        ?.joinToString(
            separator = "\n\n"
        ) { (val title = key, val description = value) ->
            "#$title:\n$description"
        }
        ?.let(::MarkDown)

    override suspend fun applyUpdates(): Either<MarkDown, Unit> = either {
        parts.forEach { part ->
            part
                .value
                .applyUpdates()
                .bind()
        }
    }
}