package org.hnau.ouroboros.app

import kotlinx.coroutines.runBlocking
import org.hnau.ouroboros.processor.impl.circle.CircleConfig
import java.io.File
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

fun main(): Unit = runBlocking {

    App.launch(
        scope = this,
        dependencies = App.Dependencies.impl(
            dbFile = File("db.sqlite"),
            circleConfig = CircleConfig(
                maxIterations = 40,
            ),
            sessionLifetime = 30.days,
            uiServerPort = 42759,
            strings = App.Strings(),
            clock = Clock.System,
        )
    )
}
