package org.hnau.bagent.app

import kotlinx.coroutines.runBlocking
import org.hnau.bagent.processor.circle.CircleConfig
import org.hnau.bagent.i18n.Strings
import java.io.File
import kotlin.time.Duration.Companion.days

fun main(): Unit = runBlocking {

    App(
        scope = this,
        dependencies = AppDependencies.impl(
            dbFile = File("db.sqlite"), //TODO
            strings = Strings(),
            circleConfig = CircleConfig(
                maxIterations = 40,
            ),
            sessionLifetime = 30.days,
            uiServerPort = 42759,
        )
    )
}
