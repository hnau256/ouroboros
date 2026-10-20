package org.hnau.bagent.app

import kotlinx.coroutines.runBlocking
import org.hnau.bagent.i18n.Strings
import java.io.File

fun main(): Unit = runBlocking {

    App(
        scope = this,
        dependencies = AppDependencies.impl(
            dbFile = File("db.sqlite"), //TODO
            strings = Strings(),
        )
    )
}

