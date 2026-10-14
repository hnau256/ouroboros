package org.hnau.bagent.processor.db.utils

import org.hnau.commons.kotlin.ifTrue
import java.sql.ResultSet

inline fun <R> buildList(
    resultSet: ResultSet,
    crossinline buildItem: ResultSet.() -> R,
): List<R> = generateSequence {
    resultSet
        .next()
        .ifTrue { resultSet.buildItem() }
}.toList()