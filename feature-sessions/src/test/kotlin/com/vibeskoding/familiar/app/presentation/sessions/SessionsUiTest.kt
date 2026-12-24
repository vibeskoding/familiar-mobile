package com.vibeskoding.familiar.app.presentation.sessions

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.session.SessionListError
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostKey
import kotlin.test.Test
import kotlin.test.assertEquals

class SessionsUiTest {
    private val computer = Computer(1, "Studio", SshAddress("studio", 22, "user"))
    private val old = HostKey("ssh-ed25519", byteArrayOf(1))
    private val new = HostKey("ssh-ed25519", byteArrayOf(2))

    private fun ui(link: LinkState, listed: ListedSessions = ListedSessions()) =
        sessionsUiOf(SessionsState(computer, link, listed)) { "SHA256:${it.blob.single()}" }

    private fun blockerFor(cause: ConnectError, refusals: Int = 0) = ui(LinkState.NeedsUser(cause, refusals)).blocker

    @Test
    fun everyDecisionOfTheUserHasItsPanel() {
        val changed = Blocker.IdentityChanged("SHA256:1", "SHA256:2")
        assertEquals(changed, blockerFor(ConnectError.IdentityChanged(old, new)))
        assertEquals(Blocker.AllowPhone(2), blockerFor(ConnectError.SignInRefused, refusals = 2))
        assertEquals(Blocker.OutdatedServer("ssh-rsa"), blockerFor(ConnectError.NoSafeAlgorithm("ssh-rsa")))
        assertEquals(Blocker.NoPhoneKey, blockerFor(ConnectError.PhoneKeyUnavailable))
    }

    @Test
    fun theCheckCommandNamesTheFileOfTheOfferedKeyType() {
        val files = mapOf("ssh-ed25519" to "ed25519", "ecdsa-sha2-nistp256" to "ecdsa", "ssh-rsa" to "rsa")
        for ((type, file) in files) {
            val expected = Blocker.VerifyIdentity("SHA256:3", "ssh-keygen -lf /etc/ssh/ssh_host_${file}_key.pub")
            assertEquals(expected, blockerFor(ConnectError.UnverifiedIdentity(HostKey(type, byteArrayOf(3)))))
        }
    }

    @Test
    fun aRetryShowsItsReasonAndNoPanel() {
        val reasons = mapOf(
            ConnectError.UnknownName to RetryReason.UnknownName,
            ConnectError.Refused to RetryReason.Refused,
            ConnectError.TimedOut to RetryReason.TimedOut,
            ConnectError.NoRoute to RetryReason.NoRoute,
            ConnectError.NotSsh to RetryReason.NotSsh,
            ConnectError.Interrupted to RetryReason.Interrupted,
        )
        for ((cause, reason) in reasons) {
            val shown = ui(LinkState.Retrying(cause, 3))
            assertEquals(ConnectionUi.Retrying(reason, 3), shown.connection)
            assertEquals(null, shown.blocker)
        }
    }

    @Test
    fun theOldListStaysBesideAProblem() {
        val problems = mapOf(
            SessionListError.CommandNotFound to ListProblem.NoCommand,
            SessionListError.CommandFailed(2, "no") to ListProblem.CommandFailed(2, "no"),
            SessionListError.UnexpectedOutput to ListProblem.NotAList,
            SessionListError.Transport(HostError.TimedOut) to ListProblem.TooSlow,
            SessionListError.Transport(HostError.Rejected("long")) to ListProblem.NotAList,
        )
        for ((error, problem) in problems) {
            val shown = ui(LinkState.Online, ListedSessions(emptyList(), readAtMillis = 5, problem = error))
            assertEquals(problem, shown.problem)
            assertEquals(5, shown.readAtMillis)
            assertEquals(emptyList(), shown.sections)
        }
    }
}
