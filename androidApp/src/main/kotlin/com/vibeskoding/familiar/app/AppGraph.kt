package com.vibeskoding.familiar.app

import android.content.Context
import androidx.compose.runtime.Composable
import com.vibeskoding.familiar.app.approvals.ApprovalsWiring
import com.vibeskoding.familiar.app.chat.ChatWiring
import com.vibeskoding.familiar.app.composer.ComposerWiring
import com.vibeskoding.familiar.app.computers.ComputersWiring
import com.vibeskoding.familiar.app.data.computer.SqlComputerRepository
import com.vibeskoding.familiar.app.data.state.SqlPhoneRecords
import com.vibeskoding.familiar.app.data.state.SqlPhoneState
import com.vibeskoding.familiar.app.data.state.StoredSettings
import com.vibeskoding.familiar.app.data.store.LocalStore
import com.vibeskoding.familiar.app.data.store.StoreDatabase
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.AppSlot
import com.vibeskoding.familiar.app.feature.ChatSlots
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.PendingFeature
import com.vibeskoding.familiar.app.feature.Platform
import com.vibeskoding.familiar.app.feature.stacked
import com.vibeskoding.familiar.app.files.FilesWiring
import com.vibeskoding.familiar.app.sessions.SessionsWiring
import com.vibeskoding.familiar.app.settings.SettingsWiring
import com.vibeskoding.familiar.app.shell.LocalData
import com.vibeskoding.familiar.app.terminal.TerminalWiring
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.host.approval.ApprovalDesk
import com.vibeskoding.familiar.host.composer.PromptDesk
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.files.DraftStore
import com.vibeskoding.familiar.host.security.AppLocker
import com.vibeskoding.familiar.host.security.PersonCheck
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.terminal.SessionTerminal
import com.vibeskoding.familiar.host.time.WallClock
import com.vibeskoding.familiar.host.transcript.SessionActivityFeed
import com.vibeskoding.familiar.host.update.AppUpdates
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** The phone itself: context, process scope, clock and the local store, which opens on its first use. */
internal class AndroidPlatform(
    override val context: Context,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    io: CoroutineDispatcher = Dispatchers.IO,
) : Platform {
    private val store = LocalStore(io) { StoreDatabase.open(context) }

    val localData: LocalData = AndroidLocalData(context, io)
    override val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatcher)
    override val clock: WallClock = WallClock(System::currentTimeMillis)
    override val phoneState: PhoneState = SqlPhoneState(store)
    override val settings: SettingsStore = StoredSettings(phoneState)
    override val records: SqlPhoneRecords = SqlPhoneRecords(store, clock)
    override val computers: ComputerRepository = SqlComputerRepository(store, clock::nowMillis)
}

/**
 * The composition root (manual constructor injection): every feature is built once, on first use. Each feature changes
 * only its own wiring class, so this file changes when a port or a feature is added.
 */
internal class AppGraph(override val platform: Platform) : AppServices {
    private val computers by lazy {
        ComputersWiring(this).apply { cardsFrom({ approvalCards.packages }, { approvalCards.feature }) }
    }
    private val approvalCards by lazy { ApprovalsWiring(this) }
    private val sessionList by lazy { SessionsWiring(this) }
    private val chat by lazy {
        ChatWiring(this, ChatSlots(composer.composer, approvalCards.decisions, composer.outgoing))
    }
    private val composer by lazy { ComposerWiring(this, approvals = approvalCards.outcomes) }
    private val terminalView by lazy { TerminalWiring(this) }
    private val files by lazy { FilesWiring(this) }
    private val settingsScreens by lazy { SettingsWiring(this, chatTexts = { chat.texts() }) }

    override val connections: HostConnections get() = computers.connections
    override val sessions: SessionDirectory get() = sessionList.directory
    override val activity: SessionActivityFeed get() = chat.activity
    override val terminal: SessionTerminal get() = terminalView.sessionTerminal
    override val prompts: PromptDesk get() = composer.prompts
    override val approvals: ApprovalDesk get() = approvalCards.desk
    override val personCheck: PersonCheck get() = approvalCards.personCheck
    override val appLocker: AppLocker get() = approvalCards.appLocker
    override val problems: ProblemRecorder get() = settingsScreens.problems
    override val updates: AppUpdates? get() = settingsScreens.updates

    /** Builds what works without a screen: the queue sends the messages that were held before a restart. */
    fun startQueue(): PromptDesk = prompts

    /** Deletes the unsaved edits of computers that were removed, now and from now on. */
    fun startDrafts(): DraftStore = files.startDrafts()

    /** Shows [content], the whole app, only while the app lock is open (US-071). */
    @Composable
    fun Locked(content: @Composable () -> Unit) = approvalCards.Locked(content)

    /** Shows "Set up Familiar" until a new person has finished it, and then [content], the app itself (US-010). */
    @Composable
    fun Setup(content: @Composable () -> Unit) = computers.Setup(content)

    /** Which places the panes draw now: a session the person looks at needs no notification (US-054.6). */
    fun placesOnScreen(places: List<Destination>) = computers.placesOnScreen(places)

    /** What concerns the whole app, drawn above every pane. */
    val notices: AppSlot by lazy { stacked(computers.notices, settingsScreens.notices) }

    /** Every feature with screens; each destination has exactly one owner (`AppGraphTest`). */
    val features: List<Feature> by lazy {
        listOf(
            sessionList.feature,
            chat.feature,
            computers.feature,
            approvalCards.feature,
            terminalView.feature,
            files.feature,
            settingsScreens.feature,
            PendingFeature(pending),
        )
    }

    /** Places whose feature does not draw them yet. */
    private companion object {
        val pending = setOf(
            Destination.Project::class,
            Destination.Agents::class,
        )
    }
}
