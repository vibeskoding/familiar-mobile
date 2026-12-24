package com.vibeskoding.familiar.app.terminal

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vibeskoding.familiar.app.adapter.terminal.AndroidPhone
import com.vibeskoding.familiar.app.adapter.terminal.DrawnDisplay
import com.vibeskoding.familiar.app.adapter.terminal.EmulatorEvents
import com.vibeskoding.familiar.app.adapter.terminal.EmulatorLook
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.AppShortcut
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.feature.OnShortcut
import com.vibeskoding.familiar.app.feature.keepsKeysForTheProgram
import com.vibeskoding.familiar.app.presentation.terminal.ChosenTextSize
import com.vibeskoding.familiar.app.presentation.terminal.TerminalPorts
import com.vibeskoding.familiar.app.presentation.terminal.TerminalQuestion
import com.vibeskoding.familiar.app.presentation.terminal.TerminalQuestions
import com.vibeskoding.familiar.app.presentation.terminal.TerminalTextSize
import com.vibeskoding.familiar.app.ui.terminal.PasswordActions
import com.vibeskoding.familiar.app.ui.terminal.TerminalActions
import com.vibeskoding.familiar.app.ui.terminal.TerminalPlaces
import com.vibeskoding.familiar.app.ui.terminal.TerminalQuestionDialog
import com.vibeskoding.familiar.app.ui.terminal.TerminalScreen
import com.vibeskoding.familiar.app.ui.terminal.TerminalScreenUi
import com.vibeskoding.familiar.core.render.visibleText
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.terminal.TerminalShortcut
import com.vibeskoding.familiar.host.terminal.DisplayEvents
import com.vibeskoding.familiar.host.terminal.TerminalOpener
import com.vibeskoding.familiar.host.terminal.TerminalPlace
import com.vibeskoding.familiar.ui.system.component.LocalMessages
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import kotlinx.coroutines.flow.map

/** The terminal view (SC-16). [newDisplay] makes what draws the characters. */
internal class TerminalFeature(
    private val services: AppServices,
    private val opener: () -> TerminalOpener,
    private val newDisplay: (DisplayEvents) -> DrawnDisplay,
) : Feature {
    private val textSize by lazy { ChosenTextSize(services.platform.settings, services.platform.scope) }

    override fun owns(destination: Destination): Boolean = destination is Destination.Terminal ||
        destination is Destination.AgentTerminal || destination is Destination.FolderTerminal

    @Composable
    override fun Content(destination: Destination, navigator: Navigator, modifier: Modifier) {
        if (destination is Destination.Terminal) SessionTerminal(destination.session, navigator, modifier)
        if (destination is Destination.AgentTerminal) AgentTerminal(destination.computerId, navigator, modifier)
        if (destination is Destination.FolderTerminal) FolderTerminal(destination, navigator, modifier)
    }

    /**
     * The program in a folder where no session could start, because nobody trusts the folder yet (US-043.1). It goes
     * back after the answer: the session is started from where the person came from.
     */
    @Composable
    private fun FolderTerminal(destination: Destination.FolderTerminal, navigator: Navigator, modifier: Modifier) {
        val folder = destination.folder
        val name = folder.trimEnd('/').substringAfterLast('/').ifEmpty { folder }
        val places = TerminalPlaces(onBack = navigator::back, onChat = null, onFiles = null)
        val trusted = TrustWays(onAccepted = navigator::back, onBack = navigator::back)
        val place = TerminalPlace.Folder(destination.computerId, folder)
        Terminal(place, PlaceTexts(visibleText(name).text, folder), places, trusted, modifier)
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
        val trusted = TrustWays(onAccepted = {}, onBack = navigator::back)
        Terminal(TerminalPlace.AgentView(computerId), PlaceTexts(title), places, trusted, modifier)
    }

    @Composable
    private fun SessionTerminal(session: SessionRef, navigator: Navigator, modifier: Modifier) {
        val known = remember(session) {
            services.sessions.session(session).map { PlaceTexts(it?.row?.name.orEmpty(), it?.row?.cwd.orEmpty()) }
        }
        val texts by known.collectAsStateWithLifecycle(PlaceTexts(""))
        val openChat = { navigator.open(Destination.Chat(session)) }
        val places = TerminalPlaces(
            onBack = navigator::back,
            onChat = openChat,
            onFiles = { navigator.open(Destination.Files(session)) },
        )
        val trusted = TrustWays(onAccepted = openChat, onBack = navigator::back)
        Terminal(TerminalPlace.Session(session), texts, places, trusted, modifier)
    }

    @Composable
    private fun Terminal(
        place: TerminalPlace,
        texts: PlaceTexts,
        places: TerminalPlaces,
        trusted: TrustWays,
        modifier: Modifier,
    ) {
        val chosenSize by textSize.size.collectAsStateWithLifecycle()
        val size = chosenSize ?: return
        val view = viewModel(key = place.toString()) {
            val phone = AndroidPhone(services.platform.context)
            val ports = TerminalPorts(opener(), services.connections, services.sessions, phone)
            OpenTerminal(place, ports, services.platform.scope, newDisplay)
        }
        val ui by view.model.ui.collectAsStateWithLifecycle()
        val isCtrlHeld by view.display.isCtrlHeld.collectAsStateWithLifecycle()
        val actions = TerminalActions(
            onKey = view.display::press,
            onCtrl = view.display::toggleCtrl,
            onPaste = view.model::paste,
            onTextSize = { picked -> textSize.change { picked } },
            onAgain = view.model::attachAgain,
        )
        FocusAfterPassword(ui.openPrompt != null, view.display)
        OnShortcut(AppShortcut.LargerText) { textSize.change(TerminalTextSize::larger) }
        OnShortcut(AppShortcut.SmallerText) { textSize.change(TerminalTextSize::smaller) }
        TerminalScreen(
            ui = TerminalScreenUi(
                title = texts.title,
                phase = ui.phase,
                textSize = size,
                isCtrlHeld = isCtrlHeld,
                hasKeyboard = LocalConfiguration.current.hasKeyboard(),
                passwordPrompt = ui.openPrompt,
            ),
            places = places,
            actions = actions,
            password = PasswordActions(view.model.password::submit, view.model.password::close),
            modifier = modifier,
        ) { terminal ->
            val look = EmulatorLook(FamiliarTheme.palette.terminal, size.size)
            val events = EmulatorEvents({ perform(it, view) }, view.model.questions::linkTapped, view.model::paste)
            view.display.Content(look, events, terminal.keepsKeysForTheProgram())
        }
        TrustRoute(ui.trust, view.model.trust, texts.folder, trusted)
        ui.question?.let { Question(it, view.model.questions) }
    }

    @Composable
    private fun Question(question: TerminalQuestion, questions: TerminalQuestions) {
        val messages = LocalMessages.current
        val problem = when (question) {
            is TerminalQuestion.CopyText -> stringResource(R.string.terminal_copy_failed)
            is TerminalQuestion.OpenLink -> stringResource(R.string.terminal_link_failed)
        }
        TerminalQuestionDialog(
            question = question,
            onAllow = { if (!questions.allow(question)) messages.show(problem) },
            onDismiss = { questions.dismiss(question) },
        )
    }

    private fun perform(shortcut: TerminalShortcut, view: OpenTerminal) = when (shortcut) {
        TerminalShortcut.Copy -> view.display.copySelection()
        TerminalShortcut.Paste -> view.model.paste()
    }
}

/** What a view says about its place; the [folder] is empty when none is known. */
private data class PlaceTexts(val title: String, val folder: String = "")

/** The password field takes the focus; when it closes, the keys belong to the terminal again. */
@Composable
private fun FocusAfterPassword(wantsPassword: Boolean, display: DrawnDisplay) {
    var hadPassword by remember { mutableStateOf(false) }
    LaunchedEffect(wantsPassword) {
        if (hadPassword && !wantsPassword) display.takeFocus()
        hadPassword = wantsPassword
    }
}

/** True while real keys are attached and usable, not only folded behind the screen. */
private fun Configuration.hasKeyboard(): Boolean = keyboard == Configuration.KEYBOARD_QWERTY &&
    hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO
