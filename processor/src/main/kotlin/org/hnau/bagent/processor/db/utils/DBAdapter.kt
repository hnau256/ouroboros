package org.hnau.bagent.processor.db.utils

import java.sql.Connection

interface DBAdapter {

    val jdbcUrl: String

    fun getConnection(): Connection

    companion object
}