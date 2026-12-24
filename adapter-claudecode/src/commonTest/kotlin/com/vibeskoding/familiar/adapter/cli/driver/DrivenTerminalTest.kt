package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.adapter.cli.LIST_SESSIONS_SCRIPT
import com.vibeskoding.familiar.core.driver.PromptTarget
import com.vibeskoding.familiar.core.driver.RewindScope
import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.terminal.PasteText
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.terminal.GuardedAction
import com.vibeskoding.familiar.host.terminal.GuardedFlow
import com.vibeskoding.familiar.host.terminal.SeenMode
import com.vibeskoding.familiar.host.terminal.TerminalSize
import com.vibeskoding.familiar.host.terminal.TypeError
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

private val SENT = Outcome.Success(Unit)
private const val JOB = "99ee0aa8"
private const val PID = 4242L
private const val ENTER = "\r"
private const val CLEAR_LINE = "\u0015"
private const val NEXT_MODE = "\u001B[Z"
private const val FRAME_MILLIS = 500L

internal open class DrivenFixture {
    protected val ref = SessionRef(1, requireNotNull(SessionId.parse("s1").getOrNull()))
    protected val cli = FakeCli()
    protected var version = "2.1.348 (the program)\n"
    protected var size = "$ROWS $COLUMNS\n"
    protected var row = SessionRow(
        id = JOB,
        sessionId = "s1",
        kind = SessionRow.KIND_BACKGROUND,
        pid = PID,
        state = "blocked",
        status = "idle",
    )

    /** What the computer lists now; the app's own list stays at [row]. */
    protected var listed: List<SessionRow>? = null

    /** Runs each time the computer is asked for its list, before it answers. */
    protected var onList: suspend () -> Unit = {}
    protected val opened = mutableListOf<Pair<String, TerminalSize>>()

    /** No version offers a rewind in the app; its drive is still tested, on the versions it was recorded on. */
    protected val withRewind = mapOf(
        "2.1.348" to setOf(GuardedAction.SwitchMode, GuardedAction.Rewind),
        "2.1.357" to setOf(GuardedAction.Rewind),
    )

    protected val terminal = terminalOf(cli)

    protected val rewindDialogOfAnother = listOf(
        "  Rewind",
        "  Restore the code and/or conversation to the point before…",
        "  ❯ (current)",
        "  ↑/↓ to navigate · enter to continue · esc to cancel",
    )

    protected fun terminalOf(channel: FakeCli) = DrivenTerminal(computerOf(channel), OneSession { row }, withRewind)

    protected fun computerOf(channel: FakeCli) = OneComputer(
        ScriptedLink(::answer, { if (it == LIST_SESSIONS_SCRIPT) onList() }) { command, view ->
            opened += command to view
            channel.also(FakeCli::draw)
        },
    )

    protected fun answer(script: String): String = when (script) {
        AttachScripts.VERSION -> version
        LIST_SESSIONS_SCRIPT -> agentsJson(listed ?: listOf(row))
        else -> size
    }

    /** Every action that presses a key. */
    protected suspend fun everyAction(): List<Outcome<Unit, TypeError>> = listOf(
        terminal.submit(ref, "hello"),
        terminal.interrupt(ref),
        terminal.perform(ref, GuardedFlow.SwitchMode(SessionMode.EditFreely)),
        terminal.perform(ref, GuardedFlow.Rewind(target("one"), RewindScope.Code)),
    )

    protected fun target(text: String, later: Int = 0) = PromptTarget("uuid", text, later)

    /** The session is always detached, whatever happened. */
    protected fun assertDetached() = assertEquals(opened.size, cli.closes)

    /** No submit key left the phone, and the box holds nothing of the message. */
    protected fun assertNotSentAndTakenBack(hint: String? = null) {
        assertTrue(ENTER !in cli.keys && cli.sent.isEmpty(), hint)
        assertEquals("", cli.draft, hint)
        assertDetached()
    }

    /** The person at the computer is attached as well; only the screen can tell, the list shows one row for the job. */
    protected fun FakeCli.onceThePasteIsIn(change: FakeCli.() -> Unit) {
        var isDone = false
        afterWrite = { key ->
            if (key == PasteText.END && !isDone) {
                isDone = true
                change()
                draw()
            }
        }
    }

    protected fun assertLeftAlone(box: FakeCli, draft: String, outcome: Outcome<Unit, TypeError>) {
        assertEquals(TypeError.Uncertain, outcome.errorOrNull())
        assertTrue(ENTER !in box.keys && CLEAR_LINE !in box.keys, box.keys.toString())
        assertEquals(draft, box.draft)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal class DrivenTerminalTest : DrivenFixture() {
    @Test
    fun aMessageIsOnePasteAndOneEnter() = runTest {
        assertEquals(SENT, terminal.submit(ref, "fix it\nplease"))
        assertEquals(listOf("\u001B[200~", "fix it\nplease", "\u001B[201~", ENTER), cli.keys)
        assertEquals(TerminalSize(COLUMNS, ROWS), opened.single().second)
        assertTrue(opened.single().first.endsWith("attach $JOB\n"))
        assertDetached()
    }

    @Test
    fun aLongMessageTellsItsProgressAndArrivesWhole() = runTest {
        val text = "x".repeat(300_000)
        val progress = mutableListOf<Float>()
        assertEquals(SENT, terminal.submit(ref, text) { progress += it })
        assertEquals(listOf(text), cli.sent)
        assertEquals(progress.sorted(), progress)
        assertEquals(0f to 1f, progress.first() to progress.last())
        assertTrue(progress.distinct().size > 5)
    }

    @Test
    fun aCancelEndsThePasteWithoutEnterAndLeavesTheBoxEmpty() = runTest {
        var pieces = 0
        cli.beforeWrite = { if (it.startsWith("x") && ++pieces == 3) awaitCancellation() else false }
        val sending = launch { terminal.submit(ref, "x".repeat(300_000)) }
        testScheduler.advanceTimeBy(1_000)
        runCurrent()
        sending.cancel()
        sending.join()
        assertTrue(ENTER !in cli.keys && cli.sent.isEmpty())
        assertEquals(listOf("\u001B[201~", "\u0015"), cli.keys.takeLast(2))
        assertEquals("", cli.draft)
        assertDetached()
    }

    @Test
    fun aDialogGetsNoKey() = runTest {
        cli.dialog = PERMISSION_DIALOG
        cli.draw()
        assertEquals(TypeError.NotAtPrompt, terminal.submit(ref, "yes").errorOrNull())
        assertEquals(TypeError.NotAtPrompt, terminal.interrupt(ref).errorOrNull())
        listOf(
            GuardedFlow.SwitchMode(SessionMode.EditFreely),
            GuardedFlow.Rewind(target("one"), RewindScope.Code),
        ).forEach { assertEquals(TypeError.NotAtPrompt, terminal.perform(ref, it).errorOrNull()) }
        assertTrue(cli.keys.isEmpty())
        assertDetached()
    }

    @Test
    fun aDialogThatOpensDuringThePasteGetsNoEnter() = runTest {
        cli.beforeWrite = {
            if (it == "\u001B[201~") cli.dialog = PERMISSION_DIALOG
            false
        }
        assertEquals(TypeError.Uncertain, terminal.submit(ref, "yes").errorOrNull())
        assertTrue(ENTER !in cli.keys)
    }

    @Test
    fun aDialogInAnUnfinishedFrameGetsNoEnter() = runTest {
        cli.afterWrite = { key ->
            if (key == PasteText.END) {
                cli.dialog = PERMISSION_DIALOG
                cli.beginFrame()
            }
        }
        assertEquals(TypeError.Uncertain, terminal.submit(ref, "yes").errorOrNull())
        assertTrue(ENTER !in cli.keys)
        assertDetached()
    }

    @Test
    fun anUnfinishedFrameIsAwaitedAndReadAgain() = runTest {
        listOf(null, PERMISSION_DIALOG).forEach { shown ->
            val slow = FakeCli()
            slow.afterWrite = { key ->
                if (key == PasteText.END) {
                    slow.dialog = shown
                    slow.beginFrame()
                    launch {
                        delay(FRAME_MILLIS)
                        assertTrue(ENTER !in slow.keys)
                        slow.endFrame()
                    }
                }
            }
            val result = terminalOf(slow).submit(ref, "yes")
            assertEquals(if (shown == null) null else TypeError.Uncertain, result.errorOrNull())
            assertEquals(shown == null, ENTER in slow.keys)
        }
    }

    @Test
    fun aDialogInAnUnfinishedFrameGetsNoModeKey() = runTest {
        cli.afterWrite = {
            cli.dialog = PERMISSION_DIALOG
            cli.beginFrame()
        }
        val flow = GuardedFlow.SwitchMode(SessionMode.PlanOnly, agreedToPass = SessionMode.EditFreely)
        assertEquals(TypeError.NotAtPrompt, terminal.perform(ref, flow).errorOrNull())
        assertEquals(listOf(NEXT_MODE), cli.keys)
        assertDetached()
    }

    @Test
    fun nothingIsTypedWhileATurnRuns() = runTest {
        cli.isWorking = true
        assertEquals(TypeError.TurnRuns, terminal.submit(ref, "hello").errorOrNull())
        cli.isWorking = false
        row = row.copy(state = "working", status = "busy")
        assertEquals(TypeError.TurnRuns, terminal.submit(ref, "hello").errorOrNull(), "a reply hides the status")
        row = row.copy(state = null, status = "idle")
        assertTrue(cli.keys.isEmpty())
        assertEquals(SENT, terminal.submit(ref, "hello"))
        assertDetached()
    }

    @Test
    fun aTurnThatBeginsDuringThePasteGetsNoEnter() = runTest {
        cli.beforeWrite = {
            if (it == PasteText.END) cli.isWorking = true
            false
        }
        assertEquals(TypeError.TurnRuns, terminal.submit(ref, "hello").errorOrNull())
        assertNotSentAndTakenBack()
    }

    @Test
    fun theListIsReadAgainJustBeforeEnter() = runTest {
        val idle = row
        val changes = mapOf(
            idle.copy(sessionId = "s2") to TypeError.Host::class,
            idle.copy(id = "77aa77aa") to TypeError.Host::class,
            idle.copy(pid = PID + 1) to TypeError.Host::class,
            idle.copy(pid = null) to TypeError.Host::class,
            idle.copy(kind = "interactive") to TypeError.HeldElsewhere::class,
            idle.copy(state = "working", status = "busy") to TypeError.TurnRuns::class,
            idle.copy(waitingFor = "permission prompt") to TypeError.NotAtPrompt::class,
            idle.copy(status = "waiting") to TypeError.NotAtPrompt::class,
            idle.copy(status = "busy") to TypeError.NotAtPrompt::class,
        )
        changes.forEach { (changed, error) ->
            listed = listOf(idle)
            cli.afterWrite = { key -> if (key == PasteText.END) listed = listOf(changed) }
            assertEquals(error, terminal.submit(ref, "hello").errorOrNull()?.let { it::class }, "$changed")
            assertNotSentAndTakenBack("$changed")
        }
        cli.afterWrite = {}
        listed = listOf(idle)
        assertEquals(SENT, terminal.submit(ref, "hello"))
        assertEquals(listOf("hello"), cli.sent)
    }

    @Test
    fun aCancelWhileTheListIsReadAgainTakesTheTextBack() = runTest {
        val sending = launch(start = CoroutineStart.LAZY) { terminal.submit(ref, "hello") }
        cli.afterWrite = { key -> if (key == PasteText.END) sending.cancel() }
        sending.join()
        assertNotSentAndTakenBack()
    }

    @Test
    fun neitherAShellCommandNorASideQuestionIsTyped() = runTest {
        for (text in listOf("!ls", " !ls", "\u200B!ls", "/btw what is this")) {
            assertEquals(TypeError.UnknownScreen, terminal.submit(ref, text).errorOrNull(), text)
        }
        assertTrue(opened.isEmpty())
        assertEquals(SENT, terminal.submit(ref, "say !ls"))
    }

    @Test
    fun ourOwnTextOfAnEarlierTryIsCleared() = runTest {
        cli.draft = "hello there"
        assertEquals(SENT, terminal.submit(ref, "hello\nthere"))
        assertEquals(listOf("hello\nthere"), cli.sent)
    }

    @Test
    fun onlyAnIdleSessionGetsAKey() = runTest {
        val idle = row
        val flows = listOf(
            GuardedFlow.SwitchMode(SessionMode.EditFreely),
            GuardedFlow.Rewind(target("one"), RewindScope.Code),
        )
        val busy = mapOf(
            idle.copy(state = "working", status = "busy") to TypeError.TurnRuns,
            idle.copy(status = "busy") to TypeError.NotAtPrompt,
            idle.copy(state = "newer", status = "newer") to TypeError.TurnRuns,
        )
        busy.forEach { (changed, error) ->
            row = changed
            assertEquals(error, terminal.submit(ref, "hello").errorOrNull(), "$changed")
            flows.forEach { assertEquals(error, terminal.perform(ref, it).errorOrNull(), "$changed") }
        }
        assertTrue(cli.keys.isEmpty())
        assertDetached()
    }

    @Test
    fun aModeIsNotSwitchedWhileATurnRuns() = runTest {
        val flow = GuardedFlow.SwitchMode(SessionMode.PlanOnly, agreedToPass = SessionMode.EditFreely)
        cli.isWorking = true
        assertEquals(TypeError.TurnRuns, terminal.perform(ref, flow).errorOrNull())
        assertTrue(cli.keys.isEmpty())
        cli.isWorking = false
        cli.beforeWrite = {
            cli.isWorking = true
            false
        }
        assertEquals(TypeError.NotAtPrompt, terminal.perform(ref, flow).errorOrNull())
        assertEquals(listOf(NEXT_MODE), cli.keys, "no second key once a turn is seen")
    }

    @Test
    fun aJobThatHoldsAnotherConversationIsNotAttached() = runTest {
        val gone = listOf(
            listOf(row.copy(sessionId = "s2")),
            listOf(row.copy(sessionId = null)),
            listOf(row, row.copy(id = "77aa77aa", pid = PID + 1)),
            listOf(row.copy(pid = null)),
            emptyList(),
        )
        gone.forEach { rows ->
            listed = rows
            everyAction().forEach { assertIs<TypeError.Host>(it.errorOrNull(), "$rows") }
            assertIs<TypeError.Host>(terminal.mode(ref).errorOrNull())
        }
        assertTrue(opened.isEmpty() && cli.keys.isEmpty())
    }

    @Test
    fun theJobComesFromTheListReadJustNow() = runTest {
        val now = row.copy(id = "77aa77aa", pid = PID + 1)
        listed = listOf(row.copy(pid = null, state = "stopped"), row.copy(sessionId = "s2"), now)
        assertEquals(SENT, terminal.submit(ref, "hello"))
        assertTrue(opened.single().first.endsWith("attach 77aa77aa\n"))
    }

    @Test
    fun aVersionThatWasNotRecordedGetsNoKey() = runTest {
        listOf("2.1.356\n", "2.1.358 (the program)\n", "").forEach {
            version = it
            everyAction().forEach { result -> assertEquals(TypeError.UnknownScreen, result.errorOrNull(), it) }
        }
        assertTrue(opened.isEmpty())
        version = "2.1.357\n"
        assertEquals(SENT, terminal.submit(ref, "hello"))
    }

    @Test
    fun aMessageThatBeginsLikeAHintIsSent() = runTest {
        val texts = listOf("Try \"npm test\" again", "Press up twice")
        texts.forEach { assertEquals(SENT, terminal.submit(ref, it)) }
        assertEquals(texts, cli.sent)
    }

    @Test
    fun aDraftThatBeginsLikeAHintIsKept() = runTest {
        cli.draft = "Try \"npm test\""
        assertEquals(TypeError.TypedElsewhere(cli.draft), terminal.submit(ref, "mine").errorOrNull())
        assertTrue(cli.keys.isEmpty())
    }

    @Test
    fun onlyTextThatWasTypedMakesAnErrorUncertain() = runTest {
        val writes = listOf("\u001B[200~", "hello", "\u001B[201~", ENTER)
        writes.forEach { failing ->
            val broken = FakeCli().apply { beforeWrite = { it == failing } }
            assertEquals(TypeError.Uncertain, terminalOf(broken).submit(ref, "hello").errorOrNull(), failing)
        }
        val ended = FakeCli().apply { hangUp() }
        val error = assertIs<TypeError.Host>(terminalOf(ended).submit(ref, "hello").errorOrNull())
        assertEquals(HostError.NotConnected, error.cause)
        assertTrue(ended.keys.isEmpty())
    }

    @Test
    fun anEnterTheComputerLosesIsUncertainAndNotRepeated() = runTest {
        cli.lost += ENTER
        assertEquals(TypeError.Uncertain, terminal.submit(ref, "hello").errorOrNull())
        assertEquals(1, cli.keys.count { it == ENTER })
    }

    @Test
    fun aDraftOfAnotherClientIsKept() = runTest {
        cli.draft = "half a thought"
        cli.draw()
        listOf(null, "half a", "half a thought more").forEach { unanswered ->
            val error = terminal.submit(ref, "mine", unanswered).errorOrNull()
            assertEquals(TypeError.TypedElsewhere("half a thought"), error)
        }
        assertTrue(cli.keys.isEmpty())
    }

    @Test
    fun aPromptTheProgramPutBackIsCleared() = runTest {
        cli.draft = "half a thought"
        cli.draw()
        assertEquals(SENT, terminal.submit(ref, "mine", "half a\nthought"))
        assertEquals("\u0015", cli.keys.first())
        assertEquals(listOf("mine"), cli.sent)
    }

    @Test
    fun textWithNothingToTypeNeverAttaches() = runTest {
        assertEquals(TypeError.NothingToType, terminal.submit(ref, "\u0003 \n").errorOrNull())
        assertTrue(opened.isEmpty())
    }

    @Test
    fun aSessionThatCannotBeUsedIsNotAttached() = runTest {
        val usable = row
        listOf(
            usable.copy(inPanel = true) to TypeError.HeldElsewhere,
            usable.copy(inOtherWindow = true) to TypeError.HeldElsewhere,
            usable.copy(waitingFor = "permission prompt") to TypeError.NotAtPrompt,
            usable.copy(status = "waiting") to TypeError.NotAtPrompt,
        ).forEach { (changed, error) ->
            row = changed
            assertEquals(error, terminal.submit(ref, "x").errorOrNull())
        }
        row = usable.copy(kind = "interactive")
        assertEquals(TypeError.HeldElsewhere, terminal.submit(ref, "x").errorOrNull())
        listOf(usable.copy(pid = null), usable.copy(id = "1; reboot")).forEach {
            row = it
            assertIs<TypeError.Host>(terminal.submit(ref, "x").errorOrNull())
        }
        row = usable
        size = "0 0\n"
        assertIs<TypeError.Host>(terminal.submit(ref, "x").errorOrNull())
        assertTrue(opened.isEmpty())
    }

    @Test
    fun aTurnIsStoppedWithOneEscape() = runTest {
        cli.isWorking = true
        cli.draw()
        assertEquals(SENT, terminal.interrupt(ref))
        assertEquals(listOf("\u001B"), cli.keys)
        assertEquals(SENT, terminal.interrupt(ref))
        assertEquals(1, cli.keys.size)
    }

    @Test
    fun aLostEscapeIsRepeatedOnlyWhileATurnIsSeen() = runTest {
        cli.isWorking = true
        cli.lost += "\u001B"
        cli.draw()
        assertEquals(SENT, terminal.interrupt(ref))
        assertEquals(2, cli.keys.size)
    }

    @Test
    fun theModeIsReadWithoutAKey() = runTest {
        cli.mode = SessionMode.PlanOnly
        cli.draw()
        assertEquals(Outcome.Success(SessionMode.PlanOnly), terminal.mode(ref))
        assertTrue(cli.keys.isEmpty())
    }

    @Test
    fun everyActionTellsTheModeItLeftBehind() = runTest {
        assertEquals(null, terminal.seenMode(ref).first())
        cli.mode = SessionMode.Auto
        terminal.submit(ref, "hello")
        assertEquals(SeenMode(SessionMode.Auto, PID), terminal.seenMode(ref).first())
        cli.mode = SessionMode.AskFirst
        terminal.perform(ref, GuardedFlow.SwitchMode(SessionMode.EditFreely))
        assertEquals(SeenMode(SessionMode.EditFreely, PID), terminal.seenMode(ref).first())
        cli.dialog = PERMISSION_DIALOG
        terminal.submit(ref, "hello")
        assertEquals(null, terminal.seenMode(ref).first(), "behind a dialog no mode is seen")
        val other = SessionRef(1, requireNotNull(SessionId.parse("s2").getOrNull()))
        assertEquals(null, terminal.seenMode(other).first())
    }

    @Test
    fun aModeIsReachedStepByStep() = runTest {
        cli.lost += NEXT_MODE
        val flow = GuardedFlow.SwitchMode(SessionMode.PlanOnly, agreedToPass = SessionMode.EditFreely)
        assertEquals(SENT, terminal.perform(ref, flow))
        assertEquals(SessionMode.PlanOnly, cli.mode)
        assertEquals(List(3) { NEXT_MODE }, cli.keys)
    }

    @Test
    fun aLooserModeOnTheWayNeedsAgreementByItsName() = runTest {
        listOf(null, SessionMode.EditFreely, SessionMode.Auto).forEach { agreed ->
            val error = terminal.perform(ref, GuardedFlow.SwitchMode(SessionMode.Auto, agreed)).errorOrNull()
            assertEquals(TypeError.PassesLooserMode(SessionMode.Bypass), error)
        }
        assertTrue(cli.keys.isEmpty())
    }

    @Test
    fun aModeTheSessionLacksEndsWhereItStarted() = runTest {
        val flow = GuardedFlow.SwitchMode(SessionMode.Auto, agreedToPass = SessionMode.Bypass)
        assertEquals(TypeError.NotOffered, terminal.perform(ref, flow).errorOrNull())
        assertEquals(SessionMode.AskFirst, cli.mode)
    }

    @Test
    fun aCancelledSwitchStillEndsAtItsTarget() = runTest {
        val flow = GuardedFlow.SwitchMode(SessionMode.PlanOnly, agreedToPass = SessionMode.EditFreely)
        val switching = launch { terminal.perform(ref, flow) }
        cli.beforeWrite = {
            switching.cancel()
            false
        }
        switching.join()
        assertEquals(SessionMode.PlanOnly, cli.mode)
        assertDetached()
    }

    @Test
    fun onlyProvenFlowsAreOfferedAndRun() = runTest {
        val expected = setOf(GuardedAction.SwitchMode, GuardedAction.Rewind)
        assertEquals(listOf(emptySet(), expected), terminal.offered(ref).toList())
        listOf(GuardedFlow.TrustFolder, GuardedFlow.SendToBackground, GuardedFlow.StopAgent("a")).forEach {
            assertEquals(TypeError.UnknownScreen, terminal.perform(ref, it).errorOrNull())
        }
        listOf("2.1.999\n", "", "2.1.348-beta\n", "error").forEach {
            version = it
            assertEquals(emptySet(), terminal.offered(ref).toList().last())
            val error = terminal.perform(ref, GuardedFlow.SwitchMode(SessionMode.EditFreely)).errorOrNull()
            assertEquals(TypeError.UnknownScreen, error)
        }
        assertTrue(opened.isEmpty())
    }

    @Test
    fun textTypedBesideOursIsNeitherSentNorCleared() = runTest {
        val idle = row
        listOf(idle.copy(state = "working", status = "busy"), idle).forEach { now ->
            val box = FakeCli()
            listed = listOf(idle)
            box.onceThePasteIsIn {
                draft += " and mine"
                listed = listOf(now)
            }
            assertLeftAlone(box, "hello and mine", terminalOf(box).submit(ref, "hello"))
        }
    }

    @Test
    fun textTypedWhileTheListIsReadAgainIsNeitherSentNorCleared() = runTest {
        onList = {
            if (cli.draft == "hello") {
                cli.draft += " and mine"
                cli.draw()
                // The new frame reaches the phone before the list does.
                yield()
            }
        }
        assertLeftAlone(cli, "hello and mine", terminal.submit(ref, "hello"))
        assertDetached()
    }

    @Test
    fun aThoughtBegunAfterOurTextWentOutIsKept() = runTest {
        cli.onceThePasteIsIn {
            sent += draft
            draft = "next thought"
        }
        assertLeftAlone(cli, "next thought", terminal.submit(ref, "hello"))
        assertDetached()
    }

    @Test
    fun aPasteMarkThatCameAfterOurTextIsNotCleared() = runTest {
        val idle = row
        // With and without a count of lines: only the box seen with our text may be cleared.
        listOf("[Pasted text #2 +40 lines]", "[Pasted text #2]").forEach { theirs ->
            val box = FakeCli()
            listed = listOf(idle)
            onList = {
                if (box.draft == "hello") {
                    box.sent += box.draft
                    box.draft = theirs
                    box.draw()
                    listed = listOf(idle.copy(state = "working", status = "busy"))
                    // The new frame reaches the phone before the list does.
                    yield()
                }
            }
            assertLeftAlone(box, theirs, terminalOf(box).submit(ref, "hello"))
        }
    }

    @Test
    fun aCancelledLongPasteLeavesTheMarkOfAnotherInTheBox() = runTest {
        val theirs = "[Pasted text #1]"
        var pieces = 0
        cli.beforeWrite = {
            if (it.startsWith("x") && ++pieces == 3) {
                // Theirs is in the box before our paste ends, and nothing of ours arrives beside it.
                cli.truncatePaste(0)
                cli.draft = theirs
                cli.draw()
                awaitCancellation()
            } else {
                false
            }
        }
        val sending = launch { terminal.submit(ref, "x".repeat(300_000)) }
        testScheduler.advanceTimeBy(1_000)
        runCurrent()
        sending.cancel()
        sending.join()
        assertEquals(PasteText.END, cli.keys.last(), "the paste is still ended")
        assertTrue(ENTER !in cli.keys && CLEAR_LINE !in cli.keys, cli.keys.toString())
        assertEquals(theirs, cli.draft)
        assertDetached()
    }

    @Test
    fun aCancelledPasteWithOtherTextInTheBoxClearsNothing() = runTest {
        val sending = launch(start = CoroutineStart.LAZY) { terminal.submit(ref, "hello") }
        cli.onceThePasteIsIn {
            draft = "mine " + draft
            sending.cancel()
        }
        sending.join()
        assertTrue(ENTER !in cli.keys && CLEAR_LINE !in cli.keys, cli.keys.toString())
        assertEquals("mine hello", cli.draft)
        assertDetached()
    }

    @Test
    fun aCancelInTheMiddleOfAShortPasteClearsTheStartOfOurText() = runTest {
        val sending = launch(start = CoroutineStart.LAZY) { terminal.submit(ref, "hello") }
        cli.afterWrite = { key ->
            if (key == "hello") {
                // Only the start of the paste arrived before it was given up.
                cli.truncatePaste(3)
                sending.cancel()
            }
        }
        sending.join()
        assertNotSentAndTakenBack()
    }
}

/** The walk through the Rewind dialog, driven on the versions it was recorded on. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class DrivenRewindTest : DrivenFixture() {
    @Test
    fun theAppOffersARewindOnNoVersion() = runTest {
        val shipped = DrivenTerminal(computerOf(cli), OneSession { row })
        val flow = GuardedFlow.Rewind(target("two"), RewindScope.Conversation)
        listOf("2.1.348" to setOf(GuardedAction.SwitchMode), "2.1.357" to emptySet()).forEach { (number, offered) ->
            version = "$number (the program)\n"
            assertEquals(offered, shipped.offered(ref).toList().last(), number)
            assertEquals(TypeError.UnknownScreen, shipped.perform(ref, flow).errorOrNull(), number)
        }
        assertTrue(opened.isEmpty())
    }

    @Test
    fun aRewindPicksThePromptAndTheChoiceByTheirWords() = runTest {
        cli.prompts = listOf("same", "other", "same", "last")
        cli.options = listOf("Restore code", "Never mind", "Restore conversation")
        val flow = GuardedFlow.Rewind(target("same", later = 1), RewindScope.Conversation)
        assertEquals(SENT, terminal.perform(ref, flow))
        assertEquals("same" to "Restore conversation", cli.restored)
        assertEquals("3", cli.keys.single { it in "1".."9" })
        assertEquals("", cli.draft)
        assertDetached()
    }

    @Test
    fun aRewindThatCannotBeDoneClosesItsDialog() = runTest {
        cli.options = listOf("Restore conversation", "Never mind")
        listOf(
            GuardedFlow.Rewind(target("two"), RewindScope.Code),
            GuardedFlow.Rewind(target("missing"), RewindScope.Conversation),
        ).forEach {
            assertEquals(TypeError.NotOffered, terminal.perform(ref, it).errorOrNull())
            assertEquals(Outcome.Success(SessionMode.AskFirst), terminal.mode(ref))
        }
        assertEquals(null, cli.restored)
    }

    @Test
    fun aRewindAsksTheListAgainBeforeEveryCommittingKey() = runTest {
        val idle = row
        val flow = GuardedFlow.Rewind(target("two"), RewindScope.Conversation)
        val moved = listOf(idle.copy(sessionId = "s2"))
        var reads = 0
        listed = listOf(idle)
        onList = { if (++reads == 2) listed = moved }
        assertIs<TypeError.Host>(terminal.perform(ref, flow).errorOrNull())
        assertTrue(cli.keys.isEmpty(), cli.keys.toString())

        listed = listOf(idle)
        onList = {}
        cli.afterWrite = { key -> if (key == ENTER) listed = moved }
        assertIs<TypeError.Host>(terminal.perform(ref, flow).errorOrNull())
        assertTrue(cli.keys.none { it in "1".."9" }, cli.keys.toString())
        assertEquals(null, cli.restored)
    }

    @Test
    fun aRewindTheListRefusesPressesNoKeyOnTheDialogOfAnother() = runTest {
        val idle = row
        var reads = 0
        listed = listOf(idle)
        onList = {
            if (++reads == 2) {
                cli.dialog = rewindDialogOfAnother
                cli.draw()
                listed = listOf(idle.copy(state = "working", status = "busy"))
                // The new frame reaches the phone before the list does.
                yield()
            }
        }
        val flow = GuardedFlow.Rewind(target("two"), RewindScope.Conversation)
        assertEquals(TypeError.TurnRuns, terminal.perform(ref, flow).errorOrNull())
        assertTrue(cli.keys.isEmpty(), cli.keys.toString())
        assertDetached()
    }

    /** The dialog can open between the last look at the list and the first key: the person, on the computer. */
    @Test
    fun aRewindDialogThatStoodThereBeforeOurKeysIsNotClosed() = runTest {
        var reads = 0
        onList = {
            if (++reads == 2) {
                cli.dialog = rewindDialogOfAnother
                cli.draw()
                yield()
            }
        }
        val flow = GuardedFlow.Rewind(target("two"), RewindScope.Conversation)
        assertEquals(TypeError.NotAtPrompt, terminal.perform(ref, flow).errorOrNull())
        assertTrue(cli.keys.isEmpty(), cli.keys.toString())
        assertDetached()
    }

    @Test
    fun aRewindNeverStopsATurnOrADraft() = runTest {
        val flow = GuardedFlow.Rewind(target("two"), RewindScope.Conversation)
        cli.isWorking = true
        cli.draw()
        assertEquals(TypeError.NotAtPrompt, terminal.perform(ref, flow).errorOrNull())
        cli.isWorking = false
        cli.draft = "mine"
        cli.draw()
        assertEquals(TypeError.TypedElsewhere("mine"), terminal.perform(ref, flow).errorOrNull())
        assertTrue(cli.keys.isEmpty())
    }
}
