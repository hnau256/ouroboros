package org.hnau.bagent.processor

sealed interface UserWaitingReason {

    data object Answer : UserWaitingReason

    data object ToolApproving : UserWaitingReason
}