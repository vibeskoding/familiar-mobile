package com.vibeskoding.familiar.app.presentation.computers

import com.vibeskoding.familiar.host.transport.ConnectError

/** Why the last attempt failed while the app keeps trying by itself; each one has a cause and one fix (US-007.5). */
enum class FailedAttempt { UnknownName, Refused, TimedOut, NoRoute, NotSsh, Interrupted }

/** The reason to show for [error]; `null` for what a screen of its own asks the person ([blockerOf]). */
internal fun failedAttemptOf(error: ConnectError?): FailedAttempt? = when (error) {
    ConnectError.Interrupted -> FailedAttempt.Interrupted

    ConnectError.NotSsh -> FailedAttempt.NotSsh

    ConnectError.NoRoute -> FailedAttempt.NoRoute

    ConnectError.TimedOut -> FailedAttempt.TimedOut

    ConnectError.Refused -> FailedAttempt.Refused

    ConnectError.UnknownName -> FailedAttempt.UnknownName

    null, ConnectError.SignInRefused, ConnectError.PhoneKeyUnavailable, is ConnectError.UnverifiedIdentity,
    is ConnectError.IdentityChanged, is ConnectError.NoSafeAlgorithm,
    -> null
}
