package com.vibeskoding.familiar.app.terminal

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vibeskoding.familiar.app.adapter.terminal.DrawnDisplay
import com.vibeskoding.familiar.app.adapter.terminal.EmulatorEvents
import com.vibeskoding.familiar.app.adapter.terminal.EmulatorLook
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.presentation.terminal.TerminalPorts
import com.vibeskoding.familiar.app.presentation.terminal.TerminalTextSize
import com.vibeskoding.familiar.app.ui.terminal.TerminalActions
import com.vibeskoding.familiar.app.ui.terminal.TerminalPlaces
import com.vibeskoding.familiar.app.ui.terminal.TerminalQuestionDialog
import com.vibeskoding.familiar.app.ui.terminal.TerminalScreen
import com.vibeskoding.familiar.app.ui.terminal.TerminalScreenUi
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.terminal.TerminalShortcut
import com.vibeskoding.familiar.host.terminal.DisplayEvents
import com.vibeskoding.familiar.host.terminal.TerminalOpener
import com.vibeskoding.familiar.host.terminal.TerminalPlace
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** The terminal view (SC-16). [newDisplay] makes what draws the characters. */
internal class TerminalFeature(
    private val services: AppServices,
    private val opener: () -> TerminalOpener,
    private val newDisplay: (DisplayEvents) -> DrawnDisplay,
) : Feature {
    /** One size for every terminal, for as long as the app runs. */
    private val textSize = MutableStateFlow(TerminalTextSize.Default)

    override fun owns(destination: Destination): Boolean =
        destination is Destination.Terminal || destination is Destination.AgentTerminal

    @Composable
    override fun Content(destination: Destination, navigator: Navigator, modifier: Modifier) {
        if (destination is Destination.Terminal) SessionTerminal(destination.session, navigator, modifier)
        if (destination is Destination.AgentTerminal) AgentTerminal(destination.computerId, navigator, modifier)
    }

    /** The program's own list of the agents of a computer (US-041.8); it has no chat and no files. */
    @Composable
    private fun AgentTerminal(computerId: Long, navigator: Navigator, modifier: Modifier) {
        val labels = remember(computerId) {
            services.platform.computers.computers().map { all ->
                all.getOrNull().orEmpty().find { it.id == computerId }?.label.orEmpty()
            }
        }
        val label by labels.collectAsStateWithLifecycle("")
        val places = TerminalPlaces(onBack = navigator::back, onChat = null, onFiles = null)
        val title = stringResource(R.string.terminal_agent_view, label)
        Terminal(TerminalPlace.AgentView(computerId), title, places, modifier)
    }

    @Composable
    private fun SessionTerminal(session: SessionRef, navigator: Navigator, modifier: Modifier) {
        val titles = remember(session) { services.sessions.session(session).map { it?.row?.name.orEmpty() } }
        val title by titles.collectAsStateWithLifecycle("")
        val places = TerminalPlaces(
            onBack = navigator::back,
            onChat = { navigator.open(Destination.Chat(session)) },
            onFiles = { navigator.open(Destination.Files(session)) },
        )
        Terminal(TerminalPlace.Session(session), title, places, modifier)
    }

    @Composable
    private fun Terminal(place: TerminalPlace, title: String, places: TerminalPlaces, modifier: Modifier) {
        val view = viewModel(key = place.toString()) {
            val phone = NoticingPhone(services.platform.context)
            val ports = TerminalPorts(opener(), services.connections, phone)
            OpenTerminal(place, ports, services.platform.scope, newDisplay)
        }
        val size by textSize.collectAsStateWithLifecycle()
        val ui by view.model.ui.collectAsStateWithLifecycle()
        val isCtrlHeld by view.display.isCtrlHeld.collectAsStateWithLifecycle()
        val actions = TerminalActions(
            onKey = view.display::press,
            onCtrl = view.display::toggleCtrl,
            onPaste = view.model::paste,
            onTextSize = { textSize.value = it },
        )
        TerminalScreen(
            ui = TerminalScreenUi(title, ui.phase, size, isCtrlHeld, LocalConfiguration.current.hasKeyboard()),
            places = places,
            actions = actions,
            onAgain = view.model::attachAgain,
            modifier = modifier,
        ) { terminal ->
            val look = EmulatorLook(FamiliarTheme.palette.terminal, size.size)
            val events = EmulatorEvents({ perform(it, view) }, view.model.questions::linkTapped, view.model::paste)
            view.display.Content(look, events, terminal)
        }
        ui.question?.let { question ->
            TerminalQuestionDialog(
                question = question,
                onAllow = { view.model.questions.allow(question) },
                onDismiss = { view.model.questions.dismiss(question) },
            )
        }
    }

    private fun perform(shortcut: TerminalShortcut, view: OpenTerminal) = when (shortcut) {
        TerminalShortcut.Copy -> view.display.copySelection()
        TerminalShortcut.Paste -> view.model.paste()
        TerminalShortcut.LargerText -> textSize.value = textSize.value.larger()
        TerminalShortcut.SmallerText -> textSize.value = textSize.value.smaller()
    }
}

/** True while real keys are attached and usable, not only folded behind the screen. */
private fun Configuration.hasKeyboard(): Boolean = keyboard == Configuration.KEYBOARD_QWERTY &&
    hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO
