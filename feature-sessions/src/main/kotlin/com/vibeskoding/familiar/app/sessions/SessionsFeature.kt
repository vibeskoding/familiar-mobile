package com.vibeskoding.familiar.app.sessions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibeskoding.familiar.adapter.cli.CliAdapterCopy
import com.vibeskoding.familiar.app.adapter.clipboard.Clipboard
import com.vibeskoding.familiar.app.feature.AppShortcut
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.feature.OnShortcut
import com.vibeskoding.familiar.app.feature.PendingFeature
import com.vibeskoding.familiar.app.presentation.sessions.SessionListModel
import com.vibeskoding.familiar.app.presentation.sessions.SessionListUi
import com.vibeskoding.familiar.app.ui.sessions.CopiedText
import com.vibeskoding.familiar.app.ui.sessions.SessionListActions
import com.vibeskoding.familiar.app.ui.sessions.SessionListScreen

/** Before the first state: one computer is assumed, so the screen says that it loads and not that it is empty. */
private val LOADING = SessionListUi(sections = null, notices = emptyList(), computerCount = 1, nowMillis = 0)

/** What the screens of this feature work with; read on first use, never while the app is wired. */
internal class SessionsParts(
    val list: SessionListModel,
    val projects: ProjectParts,
    val clipboard: Clipboard,
    val onRefresh: () -> Unit,
)

/** The screens of the sessions feature; the ones that are not built yet say so. */
internal class SessionsFeature(parts: () -> SessionsParts) : Feature {
    private val parts by lazy(parts)
    private val pending = PendingFeature(setOf(Destination.Search::class, Destination.Agents::class))

    override fun owns(destination: Destination): Boolean =
        destination == Destination.Sessions || destination == Destination.NewSession || pending.owns(destination)

    @Composable
    override fun Content(destination: Destination, navigator: Navigator, modifier: Modifier) {
        if (destination == Destination.Sessions) {
            val ui by parts.list.state.collectAsStateWithLifecycle(LOADING)
            val actions = remember(navigator) { actionsOver(navigator) }
            OnShortcut(AppShortcut.NewSession, action = actions.onNewSession)
            SessionListScreen(ui, CliAdapterCopy.commandName, actions, modifier)
        } else if (destination == Destination.NewSession) {
            NewSessionPlace(parts.projects, navigator, modifier)
        } else {
            pending.Content(destination, navigator, modifier)
        }
    }

    private fun actionsOver(navigator: Navigator) = SessionListActions(
        onOpen = { navigator.open(Destination.Chat(it)) },
        onCopy = { copied ->
            when (copied) {
                is CopiedText.Plain -> parts.clipboard.copy(copied.text)
                is CopiedText.Sensitive -> parts.clipboard.copySensitive(copied.text)
            }
        },
        onRefresh = parts.onRefresh,
        onNewSession = { navigator.open(Destination.NewSession) },
        onComputers = { navigator.open(Destination.Computers) },
        onAddComputer = { navigator.open(Destination.AddComputer) },
        onComputer = { navigator.open(Destination.ComputerDetails(it)) },
        onSettings = { navigator.open(Destination.Settings) },
    )
}
