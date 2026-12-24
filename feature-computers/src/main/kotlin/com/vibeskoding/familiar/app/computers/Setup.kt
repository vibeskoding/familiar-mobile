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
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.presentation.computers.PasswordInstall
import com.vibeskoding.familiar.app.presentation.computers.SetupModel
import com.vibeskoding.familiar.app.ui.computers.AddComputerActions
import com.vibeskoding.familiar.app.ui.computers.AddComputerScreen
import com.vibeskoding.familiar.app.ui.computers.CheckStepActions
import com.vibeskoding.familiar.app.ui.computers.ComputerDetailsScreen
import com.vibeskoding.familiar.app.ui.computers.DetailsActions
import com.vibeskoding.familiar.app.ui.computers.FormStart
import com.vibeskoding.familiar.app.ui.computers.SetupApprovals
import com.vibeskoding.familiar.app.ui.computers.SetupCheck
import com.vibeskoding.familiar.app.ui.computers.SetupDone
import com.vibeskoding.familiar.app.ui.computers.SetupFrame
import com.vibeskoding.familiar.app.ui.computers.SetupHello
import com.vibeskoding.familiar.core.computer.SetupStep
import com.vibeskoding.familiar.core.computer.place
import kotlinx.coroutines.launch

/** Shows the wizard until the person has been through it, and then [content], the whole app (US-010.1). */
@Composable
internal fun SetupGate(
    setup: SetupModel,
    ports: ComputersPorts,
    cardsPage: (() -> Feature)?,
    content: @Composable () -> Unit,
) {
    val isDone: Boolean? by setup.isDone.collectAsStateWithLifecycle(initialValue = null)
    when (isDone) {
        null -> Unit
        true -> content()
        false -> Wizard(setup, ports, cardsPage)
    }
}

/** One frame for every step, so that the frame sees a step being completed and can show it (US-010.4). */
@Composable
private fun Wizard(setup: SetupModel, ports: ComputersPorts, cardsPage: (() -> Feature)?) {
    val step by setup.step.collectAsStateWithLifecycle()
    LaunchedEffect(setup) { setup.run() }
    val back: () -> Unit = { ports.scope.launch { setup.back() } }
    val now = step
    SetupFrame(now, now.place(setup.hasApprovals), back.takeIf { now.hasWayBack }) { modifier ->
        when (now) {
            SetupStep.Hello -> SetupHello(setup::start, modifier)

            SetupStep.AddComputer -> {
                val actions = AddComputerActions(setup::save, saved = {}, cancel = back)
                AddComputerScreen(actions, modifier, FormStart(setup.typed))
            }

            is SetupStep.Identity -> OnTheWay(now.computerId, ports, back, modifier)

            is SetupStep.Key -> OnTheWay(now.computerId, ports, back, modifier)

            is SetupStep.CheckUp -> Check(now.computerId, setup, ports, modifier)

            is SetupStep.Approvals -> SetupApprovals(setup::approvalsSettled, modifier) { pageModifier ->
                val page = cardsPage?.let { remember(it) { it() } }
                page?.Content(Destination.ComputerCards(now.computerId), BackOnly(back), pageModifier)
            }

            is SetupStep.Done -> Ready(now.computerId, setup, ports, modifier)
        }
    }
}

private val SetupStep.hasWayBack: Boolean
    get() = when (this) {
        SetupStep.AddComputer, is SetupStep.Identity, is SetupStep.Key, is SetupStep.Approvals -> true
        SetupStep.Hello, is SetupStep.CheckUp, is SetupStep.Done -> false
    }

/** The wizard has no panes: a page inside it can only go back. */
private class BackOnly(private val onBack: () -> Unit) : Navigator {
    override fun open(destination: Destination) = Unit

    override fun back() = onBack()
}

/** The same screen as outside the wizard, so the words of the security questions are the same too (US-010.5). */
@Composable
private fun OnTheWay(id: Long, ports: ComputersPorts, back: () -> Unit, modifier: Modifier) {
    val model = ports.connections
    val ui by remember(id) { model.details(id) }.collectAsStateWithLifecycle(initialValue = null)
    var notStored by remember(id) { mutableStateOf(false) }
    val answers = rememberCoroutineScope()
    val text = textActionsOf(LocalContext.current, ports.phone.copies)
    val networks by produceState(emptyList<String>()) { value = ports.phone.networks() }
    val password by remember(id) { ports.keyInstall.state(id) }.collectAsStateWithLifecycle(PasswordInstall.Idle)
    ui?.let { shown ->
        val actions = DetailsActions(
            leave = back,
            retry = { ports.scope.launch { model.retry(id) } },
            trust = { identity -> answers.launch { notStored = !model.trust(id, identity) } },
            text = text,
            replaceKey = { changed -> answers.launch { notStored = !model.replaceKey(id, changed) } },
            installWithPassword = { typed, line -> ports.scope.launch { ports.keyInstall.install(id, typed, line) } },
        )
        ComputerDetailsScreen(shown.copy(password = password), notStored, actions, modifier, networks)
    }
}

/** The check-up starts by itself here; a failed row does not hold the person back (US-011.8). */
@Composable
private fun Check(id: Long, setup: SetupModel, ports: ComputersPorts, modifier: Modifier) {
    val check = rememberCheckUp(id, ports, startAtOnce = true)
    SetupCheck(check.ui, check.chosenPath, CheckStepActions(check.usePath, check.again, setup::checked), modifier)
}

@Composable
private fun Ready(id: Long, setup: SetupModel, ports: ComputersPorts, modifier: Modifier) {
    val ui by remember(id) { ports.connections.details(id) }.collectAsStateWithLifecycle(initialValue = null)
    var notStored by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    SetupDone(
        computer = ui?.computer?.label.orEmpty(),
        notStored = notStored,
        onFinish = { scope.launch { notStored = !setup.finish() } },
        modifier = modifier,
    )
}
