package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.app.presentation.computers.FailedAttempt
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.connection.OfflineReason
import com.vibeskoding.familiar.ui.system.R as SystemR

/** After this many failures in a row a VPN that is off is a likely cause (US-007.4). */
private const val ATTEMPTS_BEFORE_VPN_HINT = 3

/** The state in a word or two (US-007.1). */
@Composable
internal fun wordOf(state: ConnectionState): String = when (state) {
    ConnectionState.Idle, ConnectionState.Suspended -> stringResource(R.string.computers_state_paused)
    ConnectionState.Connecting -> stringResource(SystemR.string.state_connecting)
    is ConnectionState.Online -> stringResource(SystemR.string.state_online)
    is ConnectionState.Reconnecting -> stringResource(SystemR.string.state_retrying, state.attempt)
    is ConnectionState.Offline -> stringResource(wordOf(state.reason))
}

private fun wordOf(reason: OfflineReason): Int = when (reason) {
    OfflineReason.NoNetwork -> R.string.computers_state_no_network
    OfflineReason.Unreachable -> R.string.computers_state_unreachable
    OfflineReason.SignInRefused -> R.string.computers_state_sign_in_failed
    OfflineReason.IdentityNotTrusted -> R.string.computers_state_identity
    OfflineReason.Incompatible -> R.string.computers_state_too_old
}

/** Why the last attempt failed and what helps. */
@Composable
internal fun textOf(failure: FailedAttempt): String = stringResource(
    when (failure) {
        FailedAttempt.UnknownName -> SystemR.string.reason_unknown_name
        FailedAttempt.Refused -> SystemR.string.reason_refused
        FailedAttempt.TimedOut -> SystemR.string.reason_timed_out
        FailedAttempt.NoRoute -> SystemR.string.reason_no_route
        FailedAttempt.NotSsh -> SystemR.string.reason_not_ssh
        FailedAttempt.Interrupted -> SystemR.string.reason_interrupted
    },
)

internal fun mayNeedVpn(state: ConnectionState): Boolean =
    state is ConnectionState.Reconnecting && state.attempt >= ATTEMPTS_BEFORE_VPN_HINT
