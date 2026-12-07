package org.hnau.bagent.app

import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.time.Duration.Companion.days

fun main(): Unit = runBlocking {

    App(
        scope = this,
        dependencies = AppDependencies.impl(
            dbFile = File("db.sqlite"), //TODO
            //strings = Strings(),
            sessionLifetime = 30.days,
            uiServerPort = 42759,
        )
    )
}

