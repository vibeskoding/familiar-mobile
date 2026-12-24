package com.vibeskoding.familiar.host.computer

import com.vibeskoding.familiar.core.computer.BackgroundReason
import com.vibeskoding.familiar.core.computer.CardsFinding
import com.vibeskoding.familiar.core.computer.CliFindings
import com.vibeskoding.familiar.core.computer.CliVersion
import com.vibeskoding.familiar.core.computer.CommandFinding
import com.vibeskoding.familiar.core.computer.PermissionFinding
import com.vibeskoding.familiar.core.computer.Reach
import com.vibeskoding.familiar.core.computer.SessionsFinding
import com.vibeskoding.familiar.core.computer.VersionVerdict
import com.vibeskoding.familiar.core.computer.VersionedFeature
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.connection.OfflineReason
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.approval.CardsState
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.FakeLink
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val COMPUTER = 1L

private fun findings(command: CommandFinding = CommandFinding.Found("/usr/bin/claude", onPlainPath = true)) =
    CliFindings("/bin/bash", command, "2.1.357 (x)", PermissionFinding(null, allowsEveryCommand = false))

class CheckUpTest {
    private val connections = FakeConnections(mutableMapOf(COMPUTER to FakeLink()))
    private val profiles = CliProfiles(InMemoryPhoneState())
    private var probed: Outcome<ProbedCli, HostError> =
        Outcome.Success(ProbedCli(findings(), setOf(VersionedFeature.ModeSwitch)))
    private var listed: SessionsFinding = SessionsFinding.Works
    private var cards: CardsLook? = CardsLook { CardsFinding.Watching }
    private val asked = mutableListOf<String>()

    private fun check() = CheckUp(
        connections,
        CheckTools(
            cli = { _, chosen ->
                asked += "probe $chosen"
                probed
            },
            sessions = {
                asked += "sessions"
                listed
            },
            cards = cards,
        ),
        profiles,
    )

    @Test
    fun everyStepAddsWhatItFound() = runTest {
        val seen = check().run(COMPUTER).toList()
        assertEquals(listOf(null, Reach.Online, Reach.Online, Reach.Online, Reach.Online), seen.map { it.reach })
        val last = seen.last()
        assertEquals(findings(), last.computer)
        assertEquals(setOf(VersionedFeature.ModeSwitch), last.featuresOff)
        assertEquals(SessionsFinding.Works, last.sessions)
        assertEquals(CardsFinding.Watching, last.cards)
        assertEquals(VersionVerdict.Tested(CliVersion(2, 1, 357)), profiles.verdict(COMPUTER).first())
    }

    @Test
    fun aComputerThatCannotBeReachedIsAskedNothing() = runTest {
        connections.links.clear()
        connections.current.value = mapOf(COMPUTER to ConnectionState.Offline(OfflineReason.SignInRefused))
        assertEquals(Reach.SignInRefused, check().run(COMPUTER).toList().last().reach)
        assertEquals(emptyList(), asked)
    }

    @Test
    fun withoutAStateTheComputerIsUnreachable() = runTest {
        connections.links.clear()
        assertEquals(Reach.Unreachable, check().run(COMPUTER).toList().last().reach)
    }

    @Test
    fun aScriptThatGotNoAnswerMeansTheComputerIsGone() = runTest {
        probed = Outcome.Failure(HostError.TimedOut)
        val last = check().run(COMPUTER).toList().last()
        assertEquals(Reach.Unreachable, last.reach)
        assertNull(last.computer)
    }

    @Test
    fun withoutTheCommandNoSessionsAreAsked() = runTest {
        probed = Outcome.Success(ProbedCli(findings(CommandFinding.NotFound), emptySet()))
        val last = check().run(COMPUTER).toList().last()
        assertNull(last.sessions)
        assertEquals(listOf("probe null"), asked)
        assertNull(profiles.verdict(COMPUTER).first())
    }

    @Test
    fun theChosenPathIsProbedAndABlankOneIsForgotten() = runTest {
        profiles.choose(COMPUTER, "  /opt/my tools/claude ")
        check().run(COMPUTER).toList()
        profiles.choose(COMPUTER, "  ")
        check().run(COMPUTER).toList()
        assertEquals(listOf("probe /opt/my tools/claude", "probe null"), asked.filter { it.startsWith("probe") })
    }

    @Test
    fun aBuildWithoutCardsLooksForNone() = runTest {
        cards = null
        listed = SessionsFinding.Off(BackgroundReason.Setting)
        val last = check().run(COMPUTER).toList().last()
        assertEquals(false, last.withCards)
        assertEquals(SessionsFinding.Off(BackgroundReason.Setting), last.sessions)
        assertNull(last.cards)
    }

    @Test
    fun theStateOfTheHookFilesBecomesOneFinding() {
        assertEquals(CardsFinding.Watching, cardsFindingOf(CardsState.Watching))
        assertEquals(CardsFinding.Watching, cardsFindingOf(CardsState.Outdated))
        assertEquals(CardsFinding.Off, cardsFindingOf(CardsState.Off(declined = false)))
        assertEquals(CardsFinding.Declined, cardsFindingOf(CardsState.Off(declined = true)))
        assertEquals(CardsFinding.NeedsAttention, cardsFindingOf(CardsState.Changed))
        assertEquals(CardsFinding.NeedsAttention, cardsFindingOf(CardsState.AppTooOld))
        assertEquals(CardsFinding.NeedsAttention, cardsFindingOf(CardsState.NewPhones(emptyList())))
        assertEquals(CardsFinding.NotChecked, cardsFindingOf(CardsState.NotChecked))
    }
}
