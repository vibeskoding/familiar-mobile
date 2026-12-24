package com.vibeskoding.familiar.app.computers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibeskoding.familiar.app.presentation.computers.SetupModel
import com.vibeskoding.familiar.app.ui.computers.AddComputerActions
import com.vibeskoding.familiar.app.ui.computers.AddComputerScreen
import com.vibeskoding.familiar.app.ui.computers.CheckStepActions
import com.vibeskoding.familiar.app.ui.computers.ComputerDetailsScreen
import com.vibeskoding.familiar.app.ui.computers.DetailsActions
import com.vibeskoding.familiar.app.ui.computers.FormStart
import com.vibeskoding.familiar.app.ui.computers.SetupCheck
import com.vibeskoding.familiar.app.ui.computers.SetupDone
import com.vibeskoding.familiar.app.ui.computers.SetupFrame
import com.vibeskoding.familiar.app.ui.computers.SetupHello
import com.vibeskoding.familiar.core.computer.SetupStep
import kotlinx.coroutines.launch

/** Shows the wizard until the person has been through it, and then [content], the whole app (US-010.1). */
@Composable
internal fun SetupGate(setup: SetupModel, ports: ComputersPorts, content: @Composable () -> Unit) {
    val isDone: Boolean? by setup.isDone.collectAsStateWithLifecycle(initialValue = null)
    when (isDone) {
        null -> Unit
        true -> content()
        false -> Wizard(setup, ports)
    }
}

@Composable
private fun Wizard(setup: SetupModel, ports: ComputersPorts) {
    val step by setup.step.collectAsStateWithLifecycle()
    LaunchedEffect(setup) { setup.run() }
    val back: () -> Unit = { ports.scope.launch { setup.back() } }
    when (val now = step) {
        SetupStep.Hello -> SetupFrame(now, onBack = null) { SetupHello(setup::start, it) }

        SetupStep.AddComputer -> SetupFrame(now, back) { modifier ->
            val actions = AddComputerActions(setup::save, saved = {}, cancel = back)
            AddComputerScreen(actions, modifier, FormStart(setup.typed))
        }

        is SetupStep.Identity -> SetupFrame(now, back) { OnTheWay(now.computerId, ports, back, it) }

        is SetupStep.Key -> SetupFrame(now, back) { OnTheWay(now.computerId, ports, back, it) }

        is SetupStep.CheckUp -> SetupFrame(now, onBack = null) { Check(now.computerId, setup, ports, it) }

        is SetupStep.Done -> SetupFrame(now, onBack = null) { Ready(now.computerId, setup, ports, it) }
    }
}

/** The same screen as outside the wizard, so the words of the security questions are the same too (US-010.5). */
@Composable
private fun OnTheWay(id: Long, ports: ComputersPorts, back: () -> Unit, modifier: Modifier) {
    val model = ports.connections
    val ui by remember(id) { model.details(id) }.collectAsStateWithLifecycle(initialValue = null)
    var notStored by remember(id) { mutableStateOf(false) }
    val answers = rememberCoroutineScope()
    val text = textActionsOf(LocalContext.current)
    ui?.let { shown ->
        val actions = DetailsActions(
            leave = back,
            retry = { ports.scope.launch { model.retry(id) } },
            trust = { identity -> answers.launch { notStored = !model.trust(id, identity) } },
            text = text,
        )
        ComputerDetailsScreen(shown, notStored, actions, modifier)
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
