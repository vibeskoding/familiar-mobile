package com.vibeskoding.familiar.app

import android.content.Context
import com.vibeskoding.familiar.app.approvals.ApprovalsWiring
import com.vibeskoding.familiar.app.chat.ChatWiring
import com.vibeskoding.familiar.app.composer.ComposerWiring
import com.vibeskoding.familiar.app.computers.ComputersWiring
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.ChatSlots
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Platform
import com.vibeskoding.familiar.app.files.FilesWiring
import com.vibeskoding.familiar.app.sessions.SessionsWiring
import com.vibeskoding.familiar.app.settings.SettingsWiring
import com.vibeskoding.familiar.app.terminal.TerminalWiring
import com.vibeskoding.familiar.host.approval.ApprovalDesk
import com.vibeskoding.familiar.host.composer.PromptDesk
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.fake.InMemorySettings
import com.vibeskoding.familiar.host.security.PersonCheck
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.terminal.SessionTerminal
import com.vibeskoding.familiar.host.time.WallClock
import com.vibeskoding.familiar.host.transcript.SessionActivityFeed
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** The phone itself: context, process scope, clock and the local store. */
internal class AndroidPlatform(override val context: Context, dispatcher: CoroutineDispatcher = Dispatchers.Default) :
    Platform {
    override val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatcher)
    override val clock: WallClock = WallClock(System::currentTimeMillis)
    override val phoneState: PhoneState = InMemoryPhoneState()
    override val settings: SettingsStore = InMemorySettings()
}

/**
 * The composition root (manual constructor injection): every feature is built once, on first use. Each feature changes
 * only its own wiring class, so this file changes when a port or a feature is added.
 */
internal class AppGraph(override val platform: Platform) : AppServices {
    private val computers by lazy { ComputersWiring(this) }
    private val approvalCards by lazy { ApprovalsWiring(this) }
    private val sessionList by lazy { SessionsWiring(this) }
    private val chat by lazy { ChatWiring(this, ChatSlots(composer.composer, approvalCards.decisions)) }
    private val composer by lazy { ComposerWiring(this) }
    private val terminalView by lazy { TerminalWiring(this) }
    private val files by lazy { FilesWiring(this) }
    private val settingsScreens by lazy { SettingsWiring(this) }

    override val connections: HostConnections get() = computers.connections
    override val sessions: SessionDirectory get() = sessionList.directory
    override val activity: SessionActivityFeed get() = chat.activity
    override val terminal: SessionTerminal get() = terminalView.sessionTerminal
    override val prompts: PromptDesk get() = composer.prompts
    override val approvals: ApprovalDesk get() = approvalCards.desk
    override val personCheck: PersonCheck get() = approvalCards.personCheck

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
        )
    }
}
