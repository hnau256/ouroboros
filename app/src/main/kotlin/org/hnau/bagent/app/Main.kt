package org.hnau.bagent.app

import kotlinx.coroutines.runBlocking
import org.hnau.bagent.processor.circle.CircleConfig
import java.io.File
import kotlin.time.Duration.Companion.days

fun main(): Unit = runBlocking {

    App.launch(
        scope = this,
        dependencies = App.Dependencies.impl(
            dbFile = File("db.sqlite"), //TODO
            strings = App.Strings(),
            circleConfig = CircleConfig(
                maxIterations = 40,
            ),
            sessionLifetime = 30.days,
            uiServerPort = 42759,
        )
    )
}
