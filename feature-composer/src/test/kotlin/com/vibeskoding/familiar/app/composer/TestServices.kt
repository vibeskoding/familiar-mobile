package com.vibeskoding.familiar.app.composer

import android.content.Context
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Platform
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ProblemReason
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.core.report.ProblemState
import com.vibeskoding.familiar.core.report.ReportAction
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.session.ContextUse
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import com.vibeskoding.familiar.host.approval.ApprovalDesk
import com.vibeskoding.familiar.host.composer.ComposerPlatform
import com.vibeskoding.familiar.host.composer.ComposerPorts
import com.vibeskoding.familiar.host.composer.PromptDesk
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.fake.FakeApprovalDesk
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.FakePersonCheck
import com.vibeskoding.familiar.host.fake.FakePromptDesk
import com.vibeskoding.familiar.host.fake.FakeSessionDirectory
import com.vibeskoding.familiar.host.fake.FakeSessionTerminal
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.fake.InMemorySettings
import com.vibeskoding.familiar.host.security.AppLocker
import com.vibeskoding.familiar.host.security.PersonCheck
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.session.WakeError
import com.vibeskoding.familiar.host.terminal.GuardedFlow
import com.vibeskoding.familiar.host.terminal.SeenMode
import com.vibeskoding.familiar.host.terminal.SessionTerminal
import com.vibeskoding.familiar.host.terminal.TypeError
import com.vibeskoding.familiar.host.time.WallClock
import com.vibeskoding.familiar.host.transcript.SessionActivityFeed
import com.vibeskoding.familiar.host.update.AppUpdates
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart

internal val testSession = SessionRef(1, checkNotNull(SessionId.parse("s-1").getOrNull()))

/** Transcript and turn a test plays by hand. */
internal class TestFeed : SessionActivityFeed {
    val turnState = MutableStateFlow(TurnState.Idle)
    val items = MutableSharedFlow<TranscriptItem>()
    val use = MutableStateFlow<ContextUse?>(null)
    private var record = 0

    /** Whether somebody already followed the items each time the turn was asked for. */
    val followedBeforeTurn = mutableListOf<Boolean>()

    override fun turn(session: SessionRef): Flow<TurnState> = turnState.onStart {
        followedBeforeTurn += items.subscriptionCount.value > 0
    }

    override fun context(session: SessionRef): Flow<ContextUse?> = use

    override fun newItems(session: SessionRef): Flow<TranscriptItem> = items

    suspend fun prompt(text: String) = items.emit(TranscriptItem.Prompt(record++, text, 0, emptyList(), emptyList()))

    suspend fun failure(text: String) = items.emit(TranscriptItem.Failure(record++, text))

    suspend fun compaction() = items.emit(TranscriptItem.Compaction(record++))
}

/** The process that runs the session of the tests. */
internal const val TEST_PID = 7L

/** Records what is typed; [onSubmit] decides the answer and may wait. */
internal class TestTerminal(private val fake: FakeSessionTerminal = FakeSessionTerminal()) : SessionTerminal by fake {
    val typed = mutableListOf<String>()
    val performed get() = fake.performed
    var mode: SessionMode
        get() = fake.mode
        set(value) {
            fake.mode = value
        }
    var answer by fake::answer
    val interrupted get() = fake.interrupted
    val actions get() = fake.actions
    var onSubmit: suspend (String, (Float) -> Unit) -> Outcome<Unit, TypeError> = { _, _ -> Outcome.Success(Unit) }

    override suspend fun submit(
        session: SessionRef,
        text: String,
        unanswered: String?,
        onProgress: (Float) -> Unit,
    ): Outcome<Unit, TypeError> {
        typed += text
        return onSubmit(text, onProgress)
    }

    val seen get() = fake.seen

    override suspend fun mode(session: SessionRef): Outcome<SessionMode, TypeError> =
        fake.mode(session).map { mode -> mode.also { seen.value = SeenMode(it, TEST_PID) } }

    /** What each switch answers in turn; then [answer]. */
    val switchAnswers = ArrayDeque<Outcome<Unit, TypeError>>()

    override suspend fun perform(session: SessionRef, flow: GuardedFlow): Outcome<Unit, TypeError> {
        val usual = fake.perform(session, flow)
        val answer = switchAnswers.removeFirstOrNull() ?: usual
        val target = (flow as? GuardedFlow.SwitchMode)?.mode
        seen.value = target?.takeIf { answer is Outcome.Success }?.let { SeenMode(it, TEST_PID) }
        return answer
    }
}

/** A session list whose [launch], when there is one, must end before a session is awake. */
internal class TestDirectory(private val fake: FakeSessionDirectory = FakeSessionDirectory(listOf(entryOf(TEST_PID)))) :
    SessionDirectory by fake {
    val current get() = fake.current
    val woken get() = fake.woken
    var launch: Deferred<Unit> = CompletableDeferred(Unit)
    var wakeAnswer by fake::wakeAnswer

    override suspend fun wake(session: SessionRef): Outcome<SessionRef, WakeError> {
        launch.await()
        return fake.wake(session)
    }
}

/** Keeps what was recorded, in order. */
internal class TestProblems : ProblemRecorder {
    val problems = mutableListOf<Triple<ProblemCode, ProblemState?, ProblemReason?>>()
    val actions = mutableListOf<ReportAction>()

    override fun problem(code: ProblemCode, state: ProblemState?, error: ProblemReason?) {
        problems += Triple(code, state, error)
    }

    override fun action(action: ReportAction) {
        actions += action
    }
}

/** The other features of the app, all under the control of a test. */
internal class TestServices(
    scope: CoroutineScope,
    now: () -> Long,
    phone: PhoneState = InMemoryPhoneState(),
    context: Context? = null,
) : AppServices {
    val feed = TestFeed()
    override val terminal = TestTerminal()
    override val connections = FakeConnections().apply { current.value = mapOf(1L to ConnectionState.Online(0)) }
    override val sessions = TestDirectory()
    override val activity: SessionActivityFeed get() = feed
    override val prompts: PromptDesk = FakePromptDesk()
    override val approvals: ApprovalDesk = FakeApprovalDesk()
    override val personCheck: PersonCheck = FakePersonCheck()
    override val appLocker: AppLocker get() = error("the composer locks nothing")
    override val problems = TestProblems()
    override val updates: AppUpdates? = null
    override val platform: Platform = object : Platform {
        override val context: Context get() = checkNotNull(context) { "this test has no Android context" }
        override val scope = scope
        override val clock = WallClock(now)
        override val phoneState = phone
        override val settings: SettingsStore = InMemorySettings()
        override val records get() = error("the composer keeps no records")
        override val computers get() = error("the composer reads no saved computer")
    }

    fun connect(online: Boolean) {
        connections.current.value = mapOf(1L to if (online) ConnectionState.Online(0) else ConnectionState.Idle)
    }
}

/** The session of the tests; without a [pid] no process runs it. */
internal fun entryOf(pid: Long?) = SessionEntry(
    ref = testSession,
    computerLabel = "Desk",
    row = SessionRow(cwd = "/home/me/app", kind = SessionRow.KIND_BACKGROUND, pid = pid),
)

/** The ports of the outbox, taken from the features a test plays. */
internal fun TestServices.composerPorts() = ComposerPorts(
    platform = ComposerPlatform(platform.clock, platform.settings) { problems },
    connections = { connections },
    terminal = { terminal },
    activity = { activity },
    sessions = { sessions },
)
