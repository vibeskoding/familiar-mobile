package com.vibeskoding.familiar.app.computers

import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vibeskoding.familiar.adapter.cli.probe.CliSessionsLook
import com.vibeskoding.familiar.adapter.cli.probe.ScriptCliProbe
import com.vibeskoding.familiar.app.adapter.background.AndroidKeepAlive
import com.vibeskoding.familiar.app.adapter.background.AndroidProcessEnds
import com.vibeskoding.familiar.app.adapter.background.NoticeButton
import com.vibeskoding.familiar.app.adapter.clipboard.AndroidClipboard
import com.vibeskoding.familiar.app.adapter.clipboard.ExpiringCopy
import com.vibeskoding.familiar.app.adapter.lifecycle.ScreenWatch
import com.vibeskoding.familiar.app.adapter.network.AndroidNetworkWatch
import com.vibeskoding.familiar.app.adapter.network.localNetworks
import com.vibeskoding.familiar.app.adapter.ssh.KeystoreIdentity
import com.vibeskoding.familiar.app.adapter.ssh.SshCrypto
import com.vibeskoding.familiar.app.adapter.ssh.SshKeyInstaller
import com.vibeskoding.familiar.app.adapter.ssh.SshjConnector
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.AppSlot
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.presentation.computers.CheckUpModel
import com.vibeskoding.familiar.app.presentation.computers.ComputerRemovalModel
import com.vibeskoding.familiar.app.presentation.computers.ComputersModel
import com.vibeskoding.familiar.app.presentation.computers.ConnectionsModel
import com.vibeskoding.familiar.app.presentation.computers.KeyInstallModel
import com.vibeskoding.familiar.app.presentation.computers.SetupModel
import com.vibeskoding.familiar.app.presentation.computers.TrustRecord
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.settings.BackgroundConnection
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.host.approval.HookPackages
import com.vibeskoding.familiar.host.computer.CardsLook
import com.vibeskoding.familiar.host.computer.CheckTools
import com.vibeskoding.familiar.host.computer.CheckUp
import com.vibeskoding.familiar.host.computer.CliProfiles
import com.vibeskoding.familiar.host.computer.KeyReplacements
import com.vibeskoding.familiar.host.computer.KeySignInProbe
import com.vibeskoding.familiar.host.computer.PhoneKeyRemoval
import com.vibeskoding.familiar.host.computer.SetupProgress
import com.vibeskoding.familiar.host.connection.BackgroundHealth
import com.vibeskoding.familiar.host.connection.ChosenCommandConnections
import com.vibeskoding.familiar.host.connection.ConnectionKeeper
import com.vibeskoding.familiar.host.connection.ConnectionPool
import com.vibeskoding.familiar.host.connection.ConnectionRuntime
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.KeepAliveControl
import com.vibeskoding.familiar.host.connection.KeeperInputs
import com.vibeskoding.familiar.host.connection.noticeOf
import com.vibeskoding.familiar.host.connection.recordProblems
import com.vibeskoding.familiar.host.session.BackgroundChoice
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.vibeskoding.familiar.ui.system.R as SystemR
import java.security.MessageDigest
import kotlin.random.Random

/**
 * Computers, connections, notifications and the background service.
 *
 * Package P2 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class ComputersWiring(val services: AppServices, private val io: CoroutineDispatcher = Dispatchers.IO) {
    /** This phone's one key: it signs in, and its public half is shown. */
    private val identity = KeystoreIdentity(io, device = { Build.MODEL })
    private val pool by lazy(::startPool)

    private val health: BackgroundHealth by lazy {
        val platform = services.platform
        val ends = AndroidProcessEnds(platform.clock, io) { platform.context }
        BackgroundHealth(platform.phoneState, ends, platform.clock)
    }

    private val profiles by lazy { CliProfiles(services.platform.phoneState) }

    private val copies by lazy {
        val platform = services.platform
        val label = { platform.context.getString(SystemR.string.phone_key) }
        ExpiringCopy(AndroidClipboard(label) { platform.context }, platform.scope)
    }

    /**
     * The connection manager of the process; it starts at the first use. The scripts that look for the command are told
     * the path the person typed for the computer (US-011.4).
     */
    val connections: HostConnections by lazy {
        ChosenCommandConnections(pool) { profiles.chosenPath(it).first() }
    }

    private var cards: ApprovalCards? = null

    /**
     * The composition root hands over the hook files of the approvals, so the check-up can look for them, and the
     * [page] that sets them up, which the wizard shows as a step of its own. Without them the check-up has no row and
     * the wizard no step for the cards. It must be called before the first screen is drawn.
     */
    fun cardsFrom(packages: () -> HookPackages, page: () -> Feature) {
        cards = ApprovalCards(packages, page)
    }

    private val screens by lazy(::ports)
    private val setup by lazy {
        val progress = SetupProgress(services.platform.phoneState)
        SetupModel(screens.computers, screens.connections, progress, hasApprovals = cards != null)
    }

    /** The screens of this feature. */
    val feature: Feature = ComputersFeature { screens }

    /** Shows "Set up Familiar" until the person has finished it, and then [content], the app itself (US-010). */
    @Composable
    fun Setup(content: @Composable () -> Unit) {
        SettleCopies(copies)
        SetupGate(setup, screens, cards?.page, content)
    }

    private val places = MutableStateFlow(emptyList<Destination>())
    private val notifications = Notifications(services, ::connections, places)

    /**
     * Above every screen: that Android ended the background connection, until the person has read it (US-057.5), what
     * happened while a computer was out of reach (US-058), and the permission to notify (US-056).
     */
    val notices: AppSlot = AppSlot { _, modifier ->
        Column(modifier) {
            UnreadStop(health, services.platform.scope, Modifier)
            notifications.Notices(Modifier)
        }
    }

    /**
     * The shell says which places its panes draw now, after every change; none when it draws no pane. A session on
     * screen gets no notification (US-054.6). Being drawn is enough: whether the app itself is visible is known here.
     */
    fun placesOnScreen(places: List<Destination>) {
        this.places.value = places
    }

    private fun ports(): ComputersPorts {
        val repository = services.platform.computers
        val replacements = KeyReplacements(services.platform.phoneState)
        val computers = ComputersModel(repository, identity) { id ->
            replacements.forget(id)
            profiles.forget(id)
        }
        val trustRecord = TrustRecord(replacements, services.platform.clock)
        val connections = ConnectionsModel(computers, repository, pool, pool.problems(), trustRecord)
        val look = cards?.let { CardsLook.over(it.packages) }
        val checkUp = CheckUp(pool, CheckTools(ScriptCliProbe(), CliSessionsLook(), look), profiles)
        val background = BackgroundChoice(services.platform.phoneState)
        val installer = SshKeyInstaller(SshjConnector(identity, io))
        val keyInstall = KeyInstallModel(repository, installer, pool)
        val checkUpModel = CheckUpModel(checkUp, profiles, background)
        val probe = KeySignInProbe(repository, SshjConnector(identity, io))
        val keyRemoval = PhoneKeyRemoval(pool, identity, ::sha256Hex, probe::stillSignsIn)
        val removal = ComputerRemovalModel(computers, keyRemoval)
        val models = ComputerModels(computers, connections, checkUpModel, keyInstall, removal)
        val phone = PhoneSide(copies) { withContext(io) { localNetworks() } }
        return ComputersPorts(models, health, phone, services.platform.scope)
    }

    private fun startPool(): ConnectionPool {
        val platform = services.platform
        val connector = SshjConnector(identity, io)
        val runtime = ConnectionRuntime(platform.scope, platform.clock::nowMillis, Random.Default)
        val networks = AndroidNetworkWatch { platform.context }
        return ConnectionPool(connector, platform.computers, networks, runtime)
            .also { started ->
                platform.scope.launch { started.run() }
                platform.scope.launch { keepInBackground(started) }
                platform.scope.launch { notifications.run() }
                platform.scope.launch { recordProblems(started.problems(), services.problems) }
            }
    }

    /**
     * Applies the background rule, and holds the process alive while the rule keeps a connection (US-057). It reads
     * the sessions, which need the pool themselves, so it must not run while the pool is built.
     */
    private suspend fun keepInBackground(started: ConnectionPool): Unit = coroutineScope {
        val platform = services.platform
        val keeper = keeperOf(started)
        val service = AndroidKeepAlive(::backgroundNotification) { platform.context }
        val control = KeepAliveControl(service)
        val computers = platform.computers.computers().map { it.getOrNull().orEmpty() }
        val notice = combine(keeper.kept, started.states(), computers, ::noticeOf).distinctUntilChanged()
        launch { keeper.run() }
        launch {
            UpdatedReceiver.resumeAsked.first { it }
            keeper.resume()
        }
        launch { control.run(notice) }
        launch { health.run(control.state) }
        launch {
            service.answerButtons { button ->
                when (button) {
                    NoticeButton.Disconnect -> keeper.endBackground()
                    NoticeButton.LockNow -> services.appLocker.lockNow()
                }
            }
        }
    }

    /** The background rule of US-057. The clock also counts while the phone sleeps. */
    private fun keeperOf(started: ConnectionPool): ConnectionKeeper {
        val platform = services.platform
        val inputs = KeeperInputs(
            onScreen = ScreenWatch { platform.context }.onScreen(),
            policy = platform.settings.observe(Settings.keepConnected).map(BackgroundConnection::of),
            sessions = services.sessions.sessions(),
        )
        return ConnectionKeeper(started, inputs, SystemClock::elapsedRealtime)
    }

    companion object {
        /**
         * Prepares the cryptography of the process. It must run before anything else of the app does: while the
         * provider is swapped there is none named "BC" for a moment, and TLS that is set up then fails.
         */
        fun prepareProcess() = SshCrypto.installProvider()
    }
}

/** As the file tools of the app write a digest: lower-case hex. */
private fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

/** What the approvals hand over to this feature. */
private class ApprovalCards(val packages: () -> HookPackages, val page: () -> Feature)
