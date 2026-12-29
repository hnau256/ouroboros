package org.hnau.ouroboros.processor.impl.changes

import org.hnau.commons.gen.enumvalues.annotations.EnumValues

@EnumValues(
    valuesClassName = "ReviewedAndNot",
)
internal enum class ReviewState {
    Reviewed,
    NotReviewed,
}