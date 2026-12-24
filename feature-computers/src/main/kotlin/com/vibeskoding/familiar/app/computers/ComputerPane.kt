package com.vibeskoding.familiar.app.computers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibeskoding.familiar.app.presentation.computers.ComputerDetailsUi
import com.vibeskoding.familiar.app.presentation.computers.PasswordInstall
import com.vibeskoding.familiar.app.ui.computers.DetailsActions
import kotlinx.coroutines.launch

/** One computer as its screen needs it, on its own page and in the wizard alike. */
internal class ComputerPane(val ui: ComputerDetailsUi, val notStored: Boolean, val actions: DetailsActions)

/** `null` until the computer is read. [leave] is where the screen's way back leads. */
@Composable
internal fun rememberComputerPane(id: Long, ports: ComputersPorts, leave: () -> Unit): ComputerPane? {
    val model = ports.connections
    val ui by remember(id) { model.details(id) }.collectAsStateWithLifecycle(initialValue = null)
    var notStored by remember(id) { mutableStateOf(false) }
    val answers = rememberCoroutineScope()
    val text = textActionsOf(LocalContext.current, ports.phone.copies)
    val networks by produceState(emptyList<String>()) { value = ports.phone.networks() }
    val password by remember(id) { ports.keyInstall.state(id) }.collectAsStateWithLifecycle(PasswordInstall.Idle)
    return ui?.let { shown ->
        val actions = DetailsActions(
            leave = leave,
            retry = { ports.scope.launch { model.retry(id) } },
            trust = { identity -> answers.launch { notStored = !model.trust(id, identity) } },
            text = text,
            replaceKey = { changed -> answers.launch { notStored = !model.replaceKey(id, changed) } },
            installWithPassword = { typed, line -> ports.scope.launch { ports.keyInstall.install(id, typed, line) } },
        )
        ComputerPane(shown.copy(password = password, networks = networks), notStored, actions)
    }
}
