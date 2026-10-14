package org.hnau.bagent.processor

sealed interface InactiveReason {

    data class UserWaiting(
        val reason: UserWaitingReason,
    ) : InactiveReason

    data object Archived
}