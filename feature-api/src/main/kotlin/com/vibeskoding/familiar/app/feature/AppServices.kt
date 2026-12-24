package com.vibeskoding.familiar.app.feature

import android.content.Context
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.host.approval.ApprovalDesk
import com.vibeskoding.familiar.host.composer.PromptDesk
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.records.PhoneRecords
import com.vibeskoding.familiar.host.security.AppLocker
import com.vibeskoding.familiar.host.security.PersonCheck
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.terminal.SessionTerminal
import com.vibeskoding.familiar.host.time.WallClock
import com.vibeskoding.familiar.host.transcript.SessionActivityFeed
import com.vibeskoding.familiar.host.update.AppUpdates
import kotlinx.coroutines.CoroutineScope

/** What the process gives every feature before any feature exists. [scope] lives as long as the process. */
interface Platform {
    val context: Context
    val scope: CoroutineScope
    val clock: WallClock
    val phoneState: PhoneState
    val settings: SettingsStore
    val records: PhoneRecords
    val computers: ComputerRepository
}

/**
 * Every port a feature may use (manual constructor injection). The composition root builds each one lazily, so a
 * feature must not read a port in its own constructor: two ports may need each other.
 */
interface AppServices {
    val platform: Platform
    val connections: HostConnections
    val sessions: SessionDirectory
    val activity: SessionActivityFeed
    val terminal: SessionTerminal
    val prompts: PromptDesk
    val approvals: ApprovalDesk
    val personCheck: PersonCheck
    val appLocker: AppLocker
    val problems: ProblemRecorder

    /** The one update engine of the process; null in a build without signing keys. */
    val updates: AppUpdates?
}
