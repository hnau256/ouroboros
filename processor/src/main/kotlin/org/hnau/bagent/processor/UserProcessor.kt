package org.hnau.bagent.processor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.hnau.bagent.i18n.CircleStrings
import org.hnau.bagent.i18n.Strings
import org.hnau.bagent.processor.circle.MainCircle
import org.hnau.commons.gen.pipe.annotations.Pipe

class UserProcessor internal constructor(
    scope: CoroutineScope,
    dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val strings: Strings

        fun mainCircle(
            circleStrings: CircleStrings,
        ): MainCircle.Dependencies
    }

    init {
        scope.launch {
            MainCircle.launch(
                dependencies = dependencies.mainCircle(
                    circleStrings = dependencies.strings.circle,
                ),
            )
        }
    }
}
