package com.vibeskoding.familiar.app.data.composer

import com.vibeskoding.familiar.app.composer.TestServices
import com.vibeskoding.familiar.app.composer.composerPorts
import com.vibeskoding.familiar.app.composer.entryOf
import com.vibeskoding.familiar.app.composer.testSession
import com.vibeskoding.familiar.core.compose.NotSentReason
import com.vibeskoding.familiar.core.compose.OutboxEvent
import com.vibeskoding.familiar.core.compose.OutgoingPrompt
import com.vibeskoding.familiar.core.compose.PromptDelivery
import com.vibeskoding.familiar.core.compose.PromptLimits
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ProblemReason
import com.vibeskoding.familiar.core.report.ProblemState
import com.vibeskoding.familiar.core.report.ReportAction
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.composer.SendProblem
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.session.WakeError
import com.vibeskoding.familiar.host.terminal.TypeError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class OutboxDeskTest {
    /** One run of the app on [phone]; [stop] ends it like the system does, without a word. */
    private class App(private val test: TestScope, val phone: PhoneState = InMemoryPhoneState()) {
        private val dispatcher = StandardTestDispatcher(test.testScheduler)
        private val scope = CoroutineScope(dispatcher + Job(test.backgroundScope.coroutineContext.job))
        val services = TestServices(scope, { START + test.testScheduler.currentTime }, phone)
        val drafts = Drafts(phone, scope, dispatcher)
        val desk = OutboxDesk(services.composerPorts(), scope, OutboxStore(phone), drafts)
            .also(OutboxDesk::start)
        val typed get() = services.terminal.typed

        suspend fun send(text: String) {
            desk.send(testSession, text)
            test.runCurrent()
        }

        suspend fun items(): List<OutgoingPrompt> = desk.outgoing(testSession).first()

        fun pass(millis: Long) {
            test.advanceTimeBy(millis)
            test.runCurrent()
        }

        fun stop() = scope.cancel()
    }

    /** Sends once the desk listens: a session nobody looked at first learns what the computer does. */
    private suspend fun App.sendSettled(text: String) {
        send(text)
        pass(PromptLimits.SETTLE_MILLIS)
    }

    @Test
    fun typesOnceAndForgetsWhatTheTranscriptShows() = runTest {
        val app = App(this)
        app.sendSettled("hello")
        assertEquals(listOf("hello"), app.typed)
        assertEquals(listOf(PromptDelivery.Sent), app.items().map { it.delivery })
        app.services.feed.prompt("hello")
        runCurrent()
        assertTrue(app.items().isEmpty())
        app.pass(PromptLimits.HOLD_MILLIS)
        assertEquals(1, app.typed.size)
    }

    @Test
    fun aMessageRefusedBeforeItsFirstKeyIsNotTakenForWhatSomebodyElseTyped() = runTest {
        val app = App(this)
        app.services.terminal.onSubmit = { _, _ -> Outcome.Failure(TypeError.NotAtPrompt) }
        app.sendSettled("hello")
        app.services.feed.prompt("hello")
        runCurrent()
        assertEquals(listOf("hello"), app.items().map { it.text })
    }

    @Test
    fun aWithdrawnMessageTheTranscriptShowsIsNotSentAgain() = runTest {
        val app = App(this)
        app.services.terminal.onSubmit = { _, progress ->
            progress(1f)
            Outcome.Failure(TypeError.NotAtPrompt)
        }
        app.sendSettled("hello")
        app.services.feed.prompt("hello")
        runCurrent()
        assertTrue(app.items().isEmpty())
    }

    @Test
    fun storesThatItIsBeingSentBeforeTheFirstKey() = runTest {
        val app = App(this)
        val atFirstKey = mutableListOf<PromptDelivery?>()
        app.services.terminal.onSubmit = { _, _ ->
            val stored = checkNotNull((OutboxStore(app.phone).load() as Outcome.Success).value[testSession])
            atFirstKey += stored.items.single().delivery
            Outcome.Success(Unit)
        }
        app.sendSettled("hello")
        // What was being sent is read back as unconfirmed, never as held.
        assertEquals(listOf<PromptDelivery?>(PromptDelivery.NotSent), atFirstKey)
    }

    @Test
    fun aRestartWhileTypingNeverTypesAgain() = runTest {
        val first = App(this)
        first.services.terminal.onSubmit = { _, _ -> awaitCancellation() }
        first.sendSettled("hello")
        first.stop()

        val second = App(this, first.phone)
        second.pass(PromptLimits.CONFIRM_MILLIS)
        assertEquals(emptyList(), second.typed)
        assertEquals(NotSentReason.Unconfirmed, second.items().single().notSent)
    }

    @Test
    fun aHeldMessageSurvivesARestartAndGoesOnce() = runTest {
        val first = App(this)
        first.services.connect(online = false)
        first.send("one")
        first.send("two")
        first.pass(1_000)
        first.stop()

        val second = App(this, first.phone)
        second.pass(PromptLimits.SETTLE_MILLIS)
        assertEquals(listOf("one"), second.typed)
        second.services.feed.prompt("one")
        second.pass(PromptLimits.SETTLE_MILLIS)
        assertEquals(listOf("one", "two"), second.typed)
    }

    @Test
    fun nothingIsTypedWhenItCannotBeStoredFirst() = runTest {
        val app = App(this, FullPhone())
        app.sendSettled("hello")
        app.pass(PromptLimits.RETRY_MAX_MILLIS)
        assertEquals(emptyList(), app.typed)
        assertEquals("hello", app.items().single().text, "the text stays on the screen")
        assertEquals(SendProblem.NotStored, app.desk.view(testSession).first().problem)
    }

    @Test
    fun whatCannotBeReadIsNotWrittenOver() = runTest {
        val phone = UnreadablePhone()
        val app = App(this, phone)
        app.sendSettled("hello")
        assertEquals(0, phone.writes)
        assertEquals(emptyList(), app.typed)
    }

    @Test
    fun everyErrorButUncertainIsSafeToTryAgain() = runTest {
        val again = listOf(
            TypeError.NotAtPrompt,
            TypeError.TurnRuns,
            TypeError.HeldElsewhere,
            TypeError.TypedElsewhere("their draft"),
        )
        val never = listOf(TypeError.Uncertain, TypeError.UnknownScreen, TypeError.NothingToType)
        for (error in again + never) {
            val app = App(this)
            app.services.terminal.onSubmit = { _, _ -> Outcome.Failure(error) }
            app.sendSettled("hello")
            assertEquals(1, app.typed.size, "$error")
            assertEquals(SendProblem.Refused(error), app.desk.view(testSession).first().problem)
            app.pass(PromptLimits.RETRY_FIRST_MILLIS + PromptLimits.SETTLE_MILLIS)
            assertEquals(if (error in again) 2 else 1, app.typed.size, "$error")
            app.stop()
        }
    }

    @Test
    fun whatGoesWrongIsRecordedInCodesAndWaitingIsNot() = runTest {
        val expected = mapOf<TypeError, Triple<ProblemCode, ProblemState?, ProblemReason?>?>(
            TypeError.TurnRuns to null,
            TypeError.NotAtPrompt to null,
            TypeError.HeldElsewhere to null,
            TypeError.TypedElsewhere("their draft") to Triple(ProblemCode.SendFailed, null, ProblemReason.Refused),
            TypeError.UnknownScreen to Triple(ProblemCode.SendFailed, null, ProblemReason.Refused),
            TypeError.Uncertain to Triple(ProblemCode.SendUnconfirmed, null, ProblemReason.Timeout),
            TypeError.Host(HostError.NotConnected) to Triple(ProblemCode.SendFailed, null, ProblemReason.Offline),
            TypeError.Host(HostError.Failed("a path")) to Triple(ProblemCode.SendFailed, null, null),
        )
        for ((error, problem) in expected) {
            val app = App(this)
            app.services.terminal.onSubmit = { _, _ -> Outcome.Failure(error) }
            app.sendSettled("hello")
            assertEquals(listOfNotNull(problem), app.services.problems.problems, "$error")
            assertEquals(listOf(ReportAction.Send), app.services.problems.actions)
            app.stop()
        }
    }

    @Test
    fun aMessageThatNeverShowsIsRecordedOnce() = runTest {
        val app = App(this)
        app.sendSettled("hello")
        app.pass(2 * PromptLimits.CONFIRM_MILLIS)
        val unconfirmed = Triple(ProblemCode.SendUnconfirmed, null, ProblemReason.Timeout)
        assertEquals(listOf(unconfirmed), app.services.problems.problems.toList())
    }

    @Test
    fun aCancelledMessageWaitsForThePerson() = runTest {
        val app = App(this)
        app.services.terminal.onSubmit = { _, onProgress ->
            onProgress(HALF)
            awaitCancellation()
        }
        app.sendSettled("long")
        val typing = checkNotNull(app.desk.view(testSession).first().typing)
        assertEquals(HALF, typing.share)
        app.desk.cancel(testSession, typing.id)
        app.pass(PromptLimits.CONFIRM_MILLIS)
        assertEquals(PromptDelivery.NotSent, app.items().single().delivery)
        app.services.terminal.onSubmit = { _, _ -> Outcome.Success(Unit) }
        app.desk.tell(testSession, OutboxEvent.SendNow(typing.id))
        app.pass(PromptLimits.SETTLE_MILLIS)
        assertEquals(listOf("long", "long"), app.typed, "Retry sends it whole")
    }

    @Test
    fun compactsByItselfOnlyWhileTheSettingIsOn() = runTest {
        for (enabled in listOf(true, false)) {
            val app = App(this)
            app.services.platform.settings.set(Settings.autoCompact, enabled)
            app.sendSettled("big")
            app.services.feed.prompt("big")
            app.services.feed.failure("Prompt is too long")
            app.pass(PromptLimits.OWN_COMPACTION_MILLIS + PromptLimits.SETTLE_MILLIS)
            app.services.feed.compaction()
            app.pass(PromptLimits.SETTLE_MILLIS)
            assertEquals(if (enabled) listOf("big", "/compact", "big") else listOf("big"), app.typed)
            app.stop()
        }
    }

    @Test
    fun aRestartDoesNotCompactForTheSameError() = runTest {
        val first = App(this)
        first.sendSettled("big")
        first.services.feed.prompt("big")
        first.services.feed.failure("Prompt is too long")
        first.pass(PromptLimits.OWN_COMPACTION_MILLIS + PromptLimits.SETTLE_MILLIS)
        assertEquals(listOf("big", "/compact"), first.typed)
        first.stop()

        val second = App(this, first.phone)
        runCurrent()
        // The second feed counts from 0 again, so this is the error with the same record.
        second.services.feed.prompt("big")
        second.services.feed.failure("Prompt is too long")
        second.pass(PromptLimits.COMPACTION_START_MILLIS)
        assertEquals(emptyList(), second.typed)
    }

    @Test
    fun followsTheItemsBeforeItAsksForTheTurn() = runTest {
        repeat(RUNS) {
            val app = App(this)
            app.sendSettled("hello")
            assertEquals(listOf(true), app.services.feed.followedBeforeTurn)
            app.stop()
        }
    }

    @Test
    fun aTextTheComputerWouldRunIsNeverTyped() = runTest {
        val app = App(this)
        app.sendSettled("!rm -rf build")
        app.pass(PromptLimits.CONFIRM_MILLIS)
        assertEquals(emptyList(), app.typed)
        assertEquals("!rm -rf build", app.drafts.of(testSession).text.toString(), "it is kept for the person")
    }

    @Test
    fun listensOnlyWhileThereIsSomethingToDo() = runTest {
        val app = App(this)
        val listeners = app.services.feed.turnState.subscriptionCount
        app.sendSettled("hello")
        assertEquals(1, listeners.value)
        app.services.feed.prompt("hello")
        app.services.feed.turnState.value = TurnState.Working
        app.pass(PromptLimits.HOLD_MILLIS)
        assertEquals(1, listeners.value, "the turn may still fail")
        app.services.feed.turnState.value = TurnState.Idle
        app.pass(PromptLimits.CONFIRM_MILLIS)
        assertEquals(0, listeners.value)
    }

    @Test
    fun aDraftGoesBehindWhatIsInTheBoxAndIsKept() = runTest {
        val first = App(this)
        first.desk.draft(testSession, "one")
        first.desk.draft(testSession, "two")
        first.pass(1_000)
        first.stop()

        val dispatcher = StandardTestDispatcher(testScheduler)
        val field = Drafts(first.phone, backgroundScope, dispatcher).of(testSession)
        assertEquals("one\ntwo", field.text.toString())
        assertEquals(emptyList(), first.typed, "a draft is never sent")
    }

    @Test
    fun aMessageToASessionWithoutAProcessStartsItOnceAndGoesToIt() = runTest {
        val app = App(this)
        val sessions = app.services.sessions
        val launched = CompletableDeferred<Unit>()
        sessions.current.value = listOf(entryOf(pid = null))
        sessions.launch = launched
        app.send("one")
        app.send("two")
        app.pass(PromptLimits.CONFIRM_MILLIS)
        assertEquals(emptyList(), app.typed)
        launched.complete(Unit)
        app.pass(PromptLimits.SETTLE_MILLIS)
        assertEquals(listOf("one"), app.typed)
        app.services.feed.prompt("one")
        app.pass(PromptLimits.SETTLE_MILLIS)
        assertEquals(listOf("one", "two"), app.typed)
        assertEquals(listOf(testSession), sessions.woken)
    }

    @Test
    fun aFailedStartKeepsTheMessageAndSaysWhy() = runTest {
        val copy = checkNotNull(SessionId.parse("s-2").getOrNull())
        val answers = mapOf(
            Outcome.Failure(WakeError.FolderGone) to WakeError.FolderGone,
            Outcome.Success(testSession.copy(sessionId = copy)) to WakeError.Copied(isRemoved = false),
        )
        for ((answer, error) in answers) {
            val app = App(this)
            app.services.sessions.current.value = listOf(entryOf(pid = null))
            app.services.sessions.wakeAnswer = { answer }
            app.sendSettled("hello")
            app.pass(PromptLimits.HOLD_MILLIS)
            assertEquals(emptyList(), app.typed)
            assertEquals(NotSentReason.NotStarted, app.items().single().notSent)
            assertEquals(SendProblem.NotStarted(error), app.desk.view(testSession).first().problem)
            assertEquals(listOf(testSession), app.services.sessions.woken)
            app.stop()
        }
    }

    @Test
    fun nothingIsStartedForAMessageThatCannotBeStored() = runTest {
        val app = App(this, FullPhone())
        app.services.sessions.current.value = listOf(entryOf(pid = null))
        app.sendSettled("hello")
        assertEquals(emptyList(), app.services.sessions.woken)
        assertEquals(SendProblem.NotStored, app.desk.view(testSession).first().problem)
        assertEquals("hello", app.items().single().text)
    }

    /** Reads, but has no room for a write. */
    private class FullPhone : PhoneState {
        override fun entries(namespace: String): Flow<Outcome<Map<String, String>, RepositoryError>> =
            flowOf(Outcome.Success(emptyMap()))

        override suspend fun write(namespace: String, changes: Map<String, String?>): Outcome<Unit, RepositoryError> =
            Outcome.Failure(RepositoryError.Unavailable("full"))
    }

    private class UnreadablePhone : PhoneState {
        var writes = 0
            private set

        override fun entries(namespace: String): Flow<Outcome<Map<String, String>, RepositoryError>> =
            flowOf(Outcome.Failure(RepositoryError.Corrupt("damaged")))

        override suspend fun write(namespace: String, changes: Map<String, String?>): Outcome<Unit, RepositoryError> {
            writes++
            return Outcome.Success(Unit)
        }
    }

    private companion object {
        const val START = 1_000_000L
        const val HALF = 0.5f
        const val RUNS = 20
    }
}
