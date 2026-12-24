package com.vibeskoding.familiar.host.update

import com.vibeskoding.familiar.core.fsm.StateMachine
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.update.BlockedVersion
import com.vibeskoding.familiar.core.update.FetchedManifests
import com.vibeskoding.familiar.core.update.InstalledApp
import com.vibeskoding.familiar.core.update.PreRelease
import com.vibeskoding.familiar.core.update.ReleaseChannel
import com.vibeskoding.familiar.core.update.UpdateEvent
import com.vibeskoding.familiar.core.update.UpdatePolicy
import com.vibeskoding.familiar.core.update.UpdateSettings
import com.vibeskoding.familiar.core.update.UpdateState
import com.vibeskoding.familiar.core.update.UpdateTransition
import com.vibeskoding.familiar.core.update.UpdateVerdict
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The running app and the channel it belongs to. */
public data class UpdateSubject(val app: InstalledApp, val mainChannel: ReleaseChannel)

/** The parts that move an update onto the phone. */
public class UpdateDelivery(
    internal val files: ReleaseFiles,
    internal val installer: ReleaseInstaller,
    internal val network: UpdateNetwork,
)

/**
 * Checks, downloads and installs updates (`02-architecture.md` section 10.3).
 *
 * Checks and downloads run one at a time. Nothing here starts by itself: the daily job and the screens call it.
 */
public class UpdateEngine(
    private val subject: UpdateSubject,
    private val lookup: ManifestLookup,
    private val policy: UpdatePolicy,
    private val delivery: UpdateDelivery,
    private val settings: SettingsStore,
    private val clock: WallClock,
) {
    private val machine = StateMachine<UpdateState, UpdateEvent>(UpdateState.Idle, UpdateTransition)
    private val knownProblem = MutableStateFlow<BlockedVersion?>(null)
    private val oneAtATime = Mutex()

    public val state: StateFlow<UpdateState> = machine.state

    /** The entry about the running version when it is known to be bad (US-077). */
    public val warning: StateFlow<BlockedVersion?> = knownProblem.asStateFlow()

    /** Reads the manifests, and downloads a new version when the network allows it. No request while checks are off. */
    public suspend fun check() {
        if (!settings.observe(UpdateSettings.checkForUpdates).first()) return
        oneAtATime.withLock {
            stoppable {
                if (machine.dispatch(UpdateEvent.CheckStarted) is UpdateState.Checking) {
                    val verdict = verdict()
                    knownProblem.value = verdict.warning
                    machine.dispatch(UpdateEvent.Decided(verdict.offer))
                    if (mayDownload()) fetchFile()
                }
            }
        }
    }

    /** The person asked for the download now, on any network. */
    public suspend fun download() {
        oneAtATime.withLock { stoppable { fetchFile() } }
    }

    /** The person asked for the install. It does nothing unless a verified file is here. */
    public suspend fun install() {
        val state = machine.dispatch(UpdateEvent.InstallStarted)
        if (state is UpdateState.Installing) {
            machine.dispatch(UpdateEvent.Failed(delivery.installer.install(state.offer.manifest)))
        }
    }

    /** A check or a download that is cancelled goes back to the state it can start again from. */
    private suspend fun stoppable(work: suspend () -> Unit) {
        try {
            work()
        } finally {
            machine.dispatch(UpdateEvent.Stopped)
        }
    }

    /** Without a network the last verified manifest still warns about the running version; it never offers a file. */
    private suspend fun verdict(): UpdateVerdict {
        val now = clock.nowMillis()
        val main = lookup.fetch(subject.mainChannel)
        val fetched = FetchedManifests(main, preRelease())
        val verdict = policy.decide(subject.app, fetched, lookup.newestIssued(), now)
        return if (main != null) verdict else verdict.copy(warning = verdict.warning ?: keptWarning(now))
    }

    private suspend fun preRelease(): PreRelease {
        val wanted = subject.mainChannel == ReleaseChannel.Stable &&
            settings.observe(UpdateSettings.receivePreReleases).first()
        return if (wanted) PreRelease.Asked(lookup.fetch(ReleaseChannel.Pre)) else PreRelease.NotAsked
    }

    private suspend fun keptWarning(nowMillis: Long): BlockedVersion? {
        val kept = FetchedManifests(lookup.kept(subject.mainChannel))
        return policy.decide(subject.app, kept, lookup.newestIssued(), nowMillis).warning
    }

    private suspend fun mayDownload(): Boolean =
        settings.observe(UpdateSettings.useAnyNetwork).first() || delivery.network.isUnmetered()

    private suspend fun fetchFile() {
        val state = machine.dispatch(UpdateEvent.DownloadStarted)
        if (state !is UpdateState.Downloading) return
        val result = delivery.files.download(state.offer.manifest) { machine.dispatch(UpdateEvent.Received(it)) }
        machine.dispatch(
            when (result) {
                is Outcome.Success -> UpdateEvent.Verified
                is Outcome.Failure -> UpdateEvent.Failed(result.error)
            },
        )
    }
}
