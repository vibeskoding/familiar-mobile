package com.vibeskoding.familiar.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.computers.ComputersState
import com.vibeskoding.familiar.app.presentation.home.HomeUi
import com.vibeskoding.familiar.app.presentation.sessions.ConnectionUi
import com.vibeskoding.familiar.app.presentation.sessions.SessionsUi
import com.vibeskoding.familiar.app.ui.computers.AddComputerScreen
import com.vibeskoding.familiar.app.ui.computers.ComputersScreen
import com.vibeskoding.familiar.app.ui.sessions.BlockerScreen
import com.vibeskoding.familiar.app.ui.sessions.SessionsBar
import com.vibeskoding.familiar.app.ui.sessions.SessionsScreen
import com.vibeskoding.familiar.ui.system.R
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor

/** What the main pane shows; the session list itself is always there. */
private enum class Place { Sessions, Computers, AddComputer }

/** The texts that name the agent; only its adapter knows them. */
data class AgentCopy(val worksWith: String, val commandName: String)

/** The app's one screen: the right pane for the state, laid out by [AdaptivePanes] for the window. */
@Composable
fun HomeScreen(ui: HomeUi, actions: HomeActions, copy: AgentCopy, fold: Fold?, modifier: Modifier = Modifier) {
    var place by rememberSaveable { mutableStateOf(Place.Sessions) }
    BackHandler(enabled = place != Place.Sessions) { place = Place.Sessions }
    val sessions = ui.sessions
    Box(modifier.fillMaxSize().background(FamiliarTheme.palette.surface.background.toColor())) {
        when {
            place == Place.AddComputer -> AdaptivePanes(
                fold = fold,
                list = sessions?.let { { ListPane(it, actions, copy, onComputers = { place = Place.Computers }) } },
                main = { AddComputerScreen(actions, { place = Place.Sessions }, { place = Place.Sessions }) },
            )

            sessions == null -> AdaptivePanes(fold, list = null) {
                Start(ui.computers, copy, onAdd = { place = Place.AddComputer })
            }

            else -> AdaptivePanes(
                fold = fold,
                list = { ListPane(sessions, actions, copy, onComputers = { place = Place.Computers }) },
                main = mainPane(place, ui, sessions, actions) { place = it },
            )
        }
    }
}

/** The pane beside the list, or `null` when the list alone says everything. */
private fun mainPane(
    place: Place,
    ui: HomeUi,
    sessions: SessionsUi,
    actions: HomeActions,
    go: (Place) -> Unit,
): (@Composable () -> Unit)? = when {
    place == Place.Computers -> {
        { ComputersScreen(ui, actions, onAdd = { go(Place.AddComputer) }, onClose = { go(Place.Sessions) }) }
    }

    sessions.connection == ConnectionUi.Stopped -> {
        { BlockerScreen(sessions, ui.phoneKey, actions, onLeave = { go(Place.Computers) }) }
    }

    else -> null
}

@Composable
private fun ListPane(ui: SessionsUi, actions: HomeActions, copy: AgentCopy, onComputers: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        SessionsBar(ui, actions.refresh, onComputers)
        if (ui.connection != ConnectionUi.Stopped || ui.sections != null) {
            SessionsScreen(ui, copy.commandName, actions.refresh)
        }
    }
}

/** Before the first computer: what the app does and the one thing to do. */
@Composable
private fun Start(computers: ComputersState, copy: AgentCopy, onAdd: () -> Unit) {
    when (computers) {
        ComputersState.Loading -> Unit

        is ComputersState.Unavailable -> Box(Modifier.fillMaxSize(), Alignment.Center) {
            FamiliarText(stringResource(R.string.store_unavailable))
        }

        is ComputersState.Loaded -> Panel(
            title = stringResource(R.string.hello_title),
            actions = {
                FamiliarButton(
                    label = stringResource(R.string.add_computer),
                    onClick = onAdd,
                    weight = ButtonWeight.Primary,
                    icon = FamiliarIcon.Add,
                )
            },
        ) {
            FamiliarText(stringResource(R.string.hello_body))
            FamiliarText(copy.worksWith, colour = FamiliarTheme.palette.surface.foregroundMuted)
        }
    }
}
