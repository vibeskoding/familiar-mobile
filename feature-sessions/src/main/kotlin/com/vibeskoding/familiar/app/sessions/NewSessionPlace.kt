package com.vibeskoding.familiar.app.sessions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vibeskoding.familiar.adapter.cli.CliAdapterCopy
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.presentation.projects.NewSessionModel
import com.vibeskoding.familiar.app.presentation.projects.StartProblem
import com.vibeskoding.familiar.app.presentation.projects.StartStage
import com.vibeskoding.familiar.app.ui.projects.FolderActions
import com.vibeskoding.familiar.app.ui.projects.FolderScreen
import com.vibeskoding.familiar.app.ui.projects.NewSessionActions
import com.vibeskoding.familiar.app.ui.projects.NewSessionFields
import com.vibeskoding.familiar.app.ui.projects.NewSessionScreen
import com.vibeskoding.familiar.app.ui.projects.ProjectPicker
import com.vibeskoding.familiar.app.ui.projects.nameOf
import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts
import com.vibeskoding.familiar.ui.system.component.LocalMessages
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/** How long the person must pause before a half-written prompt is kept. */
private val DRAFT_PAUSE = 500.milliseconds

private const val NOT_BROWSING = -1L

/** New session, and the folder picker of one computer in its place while the person browses. */
@Composable
internal fun NewSessionPlace(parts: ProjectParts, navigator: Navigator, modifier: Modifier = Modifier) {
    val model = viewModel(key = "new-session") { parts.newSession() }
    val ui by model.state.collectAsStateWithLifecycle()
    val prompt = rememberTextFieldState()
    val name = rememberTextFieldState()
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    var browsing by rememberSaveable { mutableStateOf(NOT_BROWSING) }
    val choice = rememberProjectChoice(parts, model)
    KeepPrompt(prompt, model)
    OpenStarted(ui.start, model, navigator)
    if (browsing == NOT_BROWSING) {
        val actions = NewSessionActions(
            onProject = { isChoosing = true },
            onStart = { model.start(prompt.text.toString(), name.text.toString()) },
            onCancel = model::cancel,
            onBack = navigator::back,
        )
        NewSessionScreen(ui, NewSessionFields(prompt, name), CliAdapterCopy.commandName, actions, modifier)
    } else {
        val computer = browsing
        FolderPlace(
            parts = parts,
            start = ui.target?.takeIf { it.computerId == computer } ?: ProjectRef(computer, folder = ""),
            label = ui.labels[computer].orEmpty(),
            onUse = {
                choice.pick(it)
                browsing = NOT_BROWSING
            },
            onBack = { browsing = NOT_BROWSING },
        )
    }
    if (isChoosing) {
        ProjectPicker(
            ui = ui,
            onPick = {
                isChoosing = false
                choice.pick(it)
            },
            onBrowse = {
                isChoosing = false
                browsing = it
            },
            onDismiss = { isChoosing = false },
        )
    }
    choice.gone?.let { GoneFolder(it, onRemove = model::remove) { choice.gone = null } }
}

@Composable
private fun GoneFolder(project: ProjectRef, onRemove: (ProjectRef) -> Unit, onClose: () -> Unit) = ConfirmDialog(
    texts = ConfirmTexts(
        title = stringResource(R.string.projects_folder_gone),
        body = stringResource(R.string.projects_folder_gone_body, cleanName(project.folder)),
        confirm = stringResource(R.string.projects_remove),
    ),
    onConfirm = {
        onRemove(project)
        onClose()
    },
    onCancel = onClose,
)

/** Makes a picked project the current one, unless its folder is not there any more; then [gone] names it. */
private class ProjectChoice(val pick: (ProjectRef) -> Unit, goneState: MutableState<ProjectRef?>) {
    var gone: ProjectRef? by goneState
}

@Composable
private fun rememberProjectChoice(parts: ProjectParts, model: NewSessionModel): ProjectChoice {
    val messages = LocalMessages.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    return remember(parts, model, messages, resources, scope) {
        val gone = mutableStateOf<ProjectRef?>(null)
        ProjectChoice(
            pick = { project ->
                scope.launch {
                    if (parts.exists(project)) {
                        model.choose(project)
                        messages.show(resources.getString(R.string.projects_current, nameOf(project.folder)))
                    } else {
                        gone.value = project
                    }
                }
            },
            goneState = gone,
        )
    }
}

/** The folder picker of the computer in [start], opened at its folder. */
@Composable
internal fun FolderPlace(
    parts: ProjectParts,
    start: ProjectRef,
    label: String,
    onUse: (ProjectRef) -> Unit,
    onBack: () -> Unit,
) {
    val model = viewModel(key = "folders-${start.computerId}") {
        parts.folders(start.computerId, start.folder.ifEmpty { null })
    }
    val ui by model.state.collectAsStateWithLifecycle()
    BackHandler(onBack = onBack)
    val actions = FolderActions(
        onType = model::type,
        onSubmit = model::submit,
        onOpen = model::open,
        onToggleHidden = model::toggleHidden,
        onUse = { onUse(ProjectRef(start.computerId, it)) },
        onBack = onBack,
    )
    FolderScreen(ui, label, actions)
}

/** Fills in the kept prompt once, and keeps it again after every pause. */
@Composable
private fun KeepPrompt(prompt: TextFieldState, model: NewSessionModel) {
    LaunchedEffect(prompt, model) {
        if (prompt.text.isEmpty()) prompt.setTextAndPlaceCursorAtEnd(model.draft())
        snapshotFlow { prompt.text.toString() }.collectLatest {
            delay(DRAFT_PAUSE)
            model.keepDraft(it)
        }
    }
}

/**
 * Opens the chat of a session as soon as it runs. A session that waits for the person at once shows its own screen on
 * top. A folder that nobody trusted yet opens in the terminal, which asks about it (US-043.1); nothing runs then, the
 * prompt and the project stay here, and the person starts again. The app never answers such a question.
 */
@Composable
private fun OpenStarted(start: StartStage, model: NewSessionModel, navigator: Navigator) {
    val currentNavigator by rememberUpdatedState(navigator)
    val messages = LocalMessages.current
    val resources by rememberUpdatedState(LocalResources.current)
    LaunchedEffect(start, model) {
        val problem = (start as? StartStage.Failed)?.problem
        if (problem is StartProblem.NotTrusted) {
            model.leaveForTrust(problem.project)
            messages.show(resources.getString(R.string.new_session_not_trusted, nameOf(problem.project.folder)))
            currentNavigator.open(Destination.FolderTerminal(problem.project.computerId, problem.project.folder))
        }
        if (start is StartStage.Started) {
            model.finish()
            currentNavigator.open(Destination.Chat(start.session))
            if (start.asksFirst) currentNavigator.open(Destination.Terminal(start.session))
        }
    }
}
