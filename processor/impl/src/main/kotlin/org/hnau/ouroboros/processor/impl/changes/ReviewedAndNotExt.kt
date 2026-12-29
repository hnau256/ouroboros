package org.hnau.ouroboros.processor.impl.changes

internal fun <K, V> emptyReviewedAndNot(): ReviewedAndNot<Map<K, V>> = ReviewedAndNot(
    reviewed = emptyMap(),
    notReviewed = emptyMap(),
)

internal fun <K, V> ReviewedAndNot<Map<K, V>>.addNotReviewed(
    key: K,
    value: V,
): ReviewedAndNot<Map<K, V>> = ReviewedAndNot(
    reviewed = reviewed,
    notReviewed = notReviewed + (key to value),
)

internal fun <K, V> ReviewedAndNot<Map<K, V>>.markReviewed(): ReviewedAndNot<Map<K, V>> =
    ReviewedAndNot(
        reviewed = reviewed + notReviewed,
        notReviewed = emptyMap(),
    )