package org.hnau.bagent.processor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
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
            strings: MainCircle.Strings,
        ): MainCircle.Dependencies
    }

    data class Strings(
        val mainCircle: MainCircle.Strings = MainCircle.Strings(),
    )

    init {
        scope.launch {
            MainCircle.launch(
                dependencies = dependencies.mainCircle(
                    strings = dependencies.strings.mainCircle,
                ),
            )
        }
    }
}
