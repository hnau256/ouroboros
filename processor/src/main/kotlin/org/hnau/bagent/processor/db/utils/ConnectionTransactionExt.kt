package org.hnau.bagent.processor.db.utils

import java.sql.Connection

internal inline fun <T> Connection.inTransaction(
    block: Connection.() -> T,
): T {
    val previousAutoCommit = autoCommit
    autoCommit = false
    try {
        val result = block()
        commit()
        return result
    } catch (t: Throwable) {
        rollback()
        throw t
    } finally {
        autoCommit = previousAutoCommit
    }
}
