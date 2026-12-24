package com.vibeskoding.familiar.app.computers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibeskoding.familiar.app.adapter.clipboard.ExpiringCopy
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.presentation.computers.CheckUpModel
import com.vibeskoding.familiar.app.presentation.computers.ComputerRemovalModel
import com.vibeskoding.familiar.app.presentation.computers.ComputersModel
import com.vibeskoding.familiar.app.presentation.computers.ConnectionsModel
import com.vibeskoding.familiar.app.presentation.computers.HealthUi
import com.vibeskoding.familiar.app.presentation.computers.KeyInstallModel
import com.vibeskoding.familiar.app.presentation.computers.PasswordInstall
import com.vibeskoding.familiar.app.ui.computers.AddComputerActions
import com.vibeskoding.familiar.app.ui.computers.AddComputerScreen
import com.vibeskoding.familiar.app.ui.computers.BackgroundStopNotice
import com.vibeskoding.familiar.app.ui.computers.ComputerDetailsScreen
import com.vibeskoding.familiar.app.ui.computers.ComputersActions
import com.vibeskoding.familiar.app.ui.computers.ComputersScreen
import com.vibeskoding.familiar.app.ui.computers.DetailsActions
import com.vibeskoding.familiar.host.connection.BackgroundHealth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What the screens of the feature work with. [scope] lives as long as the process: leaving a screen loses no tap. */
internal class ComputersPorts(
    private val models: ComputerModels,
    val health: BackgroundHealth,
    val phone: PhoneSide,
    val scope: CoroutineScope,
) {
    val computers: ComputersModel get() = models.computers
    val connections: ConnectionsModel get() = models.connections
    val checkUp: CheckUpModel get() = models.checkUp
    val keyInstall: KeyInstallModel get() = models.keyInstall
    val removal: ComputerRemovalModel get() = models.removal
}

/** What the screens take from the phone itself: its clipboard, and the networks it is in now. */
internal class PhoneSide(val copies: ExpiringCopy, val networks: suspend () -> List<String>)

/** The state holders of the screens. */
internal class ComputerModels(
    val computers: ComputersModel,
    val connections: ConnectionsModel,
    val checkUp: CheckUpModel,
    val keyInstall: KeyInstallModel,
    val removal: ComputerRemovalModel,
)

/** The screens of the computers; [ports] are asked for only when the first one is drawn. */
internal class ComputersFeature(ports: () -> ComputersPorts) : Feature {
    private val ports by lazy(ports)

    override fun owns(destination: Destination): Boolean = destination == Destination.Computers ||
        destination == Destination.AddComputer || destination is Destination.ComputerDetails

    @Composable
    override fun Content(destination: Destination, navigator: Navigator, modifier: Modifier) {
        when {
            destination == Destination.Computers -> Computers(ports, navigator, modifier)
            destination == Destination.AddComputer -> AddComputer(ports, navigator, modifier)
            destination is Destination.ComputerDetails -> Details(destination.computerId, ports, navigator, modifier)
        }
    }
}

@Composable
private fun Computers(ports: ComputersPorts, navigator: Navigator, modifier: Modifier) {
    val ui by ports.connections.overview.collectAsStateWithLifecycle(initialValue = null)
    val stops by ports.health.stops.collectAsStateWithLifecycle(initialValue = emptyList())
    val unseen by ports.health.unseen.collectAsStateWithLifecycle(initialValue = null)
    val context = LocalContext.current
    val removal by ports.removal.report.collectAsStateWithLifecycle()
    ui?.let { shown ->
        ComputersScreen(
            ui = shown,
            health = HealthUi(stops, unseen),
            actions = ComputersActions(
                back = navigator::back,
                add = { navigator.open(Destination.AddComputer) },
                open = { navigator.open(Destination.ComputerDetails(it.id)) },
                remove = { ports.scope.launch { ports.removal.remove(it) } },
                removeWithKey = { ports.scope.launch { ports.removal.removeWithKey(it) } },
                putReportAway = ports.removal::putAway,
                putStopAway = { ports.scope.launch { ports.health.putAway() } },
                text = textActionsOf(context, ports.phone.copies),
            ),
            modifier = modifier,
            removal = removal,
        )
    }
}

/** The unread notice of [health], or nothing. */
@Composable
internal fun UnreadStop(health: BackgroundHealth, scope: CoroutineScope, modifier: Modifier) {
    val unseen by health.unseen.collectAsStateWithLifecycle(initialValue = null)
    unseen?.let { stop -> BackgroundStopNotice(stop, { scope.launch { health.putAway() } }, modifier) }
}

@Composable
private fun AddComputer(ports: ComputersPorts, navigator: Navigator, modifier: Modifier) {
    AddComputerScreen(
        actions = AddComputerActions(
            save = ports.computers::save,
            saved = { computer ->
                // The filled form is done with; Back leads to where it was opened.
                navigator.back()
                navigator.open(Destination.ComputerDetails(computer.id))
            },
            cancel = navigator::back,
        ),
        modifier = modifier,
    )
}

@Composable
private fun Details(id: Long, ports: ComputersPorts, navigator: Navigator, modifier: Modifier) {
    val model = ports.connections
    val ui by remember(id) { model.details(id) }.collectAsStateWithLifecycle(initialValue = null)
    var notStored by remember(id) { mutableStateOf(false) }
    val context = LocalContext.current
    val answers = rememberCoroutineScope()
    LaunchedEffect(id) { model.connect(id) }
    val networks by produceState(emptyList<String>()) { value = ports.phone.networks() }
    val password by remember(id) { ports.keyInstall.state(id) }.collectAsStateWithLifecycle(PasswordInstall.Idle)
    ui?.let { shown ->
        ComputerDetailsScreen(
            ui = shown.copy(password = password),
            checkUp = { ComputerSetUp(id, ports) { navigator.open(Destination.ComputerCards(id)) } },
            notStored = notStored,
            networks = networks,
            actions = DetailsActions(
                leave = navigator::back,
                retry = { ports.scope.launch { model.retry(id) } },
                trust = { identity -> answers.launch { notStored = !model.trust(id, identity) } },
                text = textActionsOf(context, ports.phone.copies),
                rename = { label -> ports.computers.rename(shown.computer, label) },
                replaceKey = { changed -> answers.launch { notStored = !model.replaceKey(id, changed) } },
                installWithPassword = { typed, line ->
                    ports.scope.launch { ports.keyInstall.install(id, typed, line) }
                },
            ),
            modifier = modifier,
        )
    }
}
