package org.hnau.bagent.processor.circle.async

import org.hnau.commons.gen.fold.annotations.Fold

@Fold
sealed interface AsyncLaunchError {

    data object AlreadyLaunched : AsyncLaunchError
}