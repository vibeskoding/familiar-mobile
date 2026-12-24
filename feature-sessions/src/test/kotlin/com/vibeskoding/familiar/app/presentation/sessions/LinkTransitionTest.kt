package com.vibeskoding.familiar.app.presentation.sessions

import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostKey
import kotlin.test.Test
import kotlin.test.assertEquals

class LinkTransitionTest {
    private val key = HostKey("ssh-ed25519", byteArrayOf(1))
    private val retried = listOf(
        ConnectError.UnknownName,
        ConnectError.Refused,
        ConnectError.TimedOut,
        ConnectError.NoRoute,
        ConnectError.NotSsh,
        ConnectError.Interrupted,
    )
    private val forTheUser = listOf(
        ConnectError.UnverifiedIdentity(key),
        ConnectError.IdentityChanged(key, key),
        ConnectError.NoSafeAlgorithm("aes128-cbc"),
        ConnectError.PhoneKeyUnavailable,
    )

    private fun after(vararg events: LinkEvent): LinkState {
        val start: LinkState = LinkState.Connecting()
        return events.fold(start) { state, event -> LinkTransition.next(state, event) }
    }

    @Test
    fun networkFailuresAreRetriedAndCounted() {
        for (cause in retried) {
            val failed = LinkEvent.Failed(cause)
            assertEquals(LinkState.Retrying(cause, 1), after(failed))
            assertEquals(LinkState.Retrying(cause, 2), after(failed, LinkEvent.Dialled, failed))
            val afterSuccess = after(failed, LinkEvent.Dialled, LinkEvent.SignedIn, failed)
            assertEquals(LinkState.Retrying(cause, 1), afterSuccess)
        }
    }

    @Test
    fun whatOnlyTheUserCanSolveIsNotRetried() {
        for (cause in forTheUser) assertEquals(LinkState.NeedsUser(cause, 0), after(LinkEvent.Failed(cause)))
    }

    @Test
    fun refusalsAreCountedUntilTheComputerAccepts() {
        val refused = LinkEvent.Failed(ConnectError.SignInRefused)
        fun refusedTimes(times: Int) = LinkState.NeedsUser(ConnectError.SignInRefused, times)
        assertEquals(refusedTimes(1), after(refused))
        assertEquals(refusedTimes(2), after(refused, LinkEvent.Dialled, refused))
        assertEquals(refusedTimes(1), after(refused, LinkEvent.Dialled, LinkEvent.SignedIn, refused))
    }
}
