package org.hnau.ouroboros.processor.impl

import kotlinx.coroutines.CoroutineScope
import org.hnau.ouroboros.processor.api.UsersProcessor

suspend fun UsersProcessor.Companion.create(
    scope: CoroutineScope,
    inputs: UsersProcessorImplDependenciesInputs,
): UsersProcessor = UsersProcessorImpl
    .create(
        scope = scope,
        inputs = inputs,
    )
    .api
