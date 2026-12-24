package com.vibeskoding.familiar.app.sessions

import android.content.res.Resources
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibeskoding.familiar.adapter.cli.CliAdapterCopy
import com.vibeskoding.familiar.app.feature.AppShortcut
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.feature.OnShortcut
import com.vibeskoding.familiar.app.presentation.sessions.ListEvent
import com.vibeskoding.familiar.app.presentation.sessions.ListNews
import com.vibeskoding.familiar.app.presentation.sessions.ProjectUi
import com.vibeskoding.familiar.app.presentation.sessions.SessionListUi
import com.vibeskoding.familiar.app.presentation.sessions.SessionOrganiser
import com.vibeskoding.familiar.app.ui.projects.nameOf
import com.vibeskoding.familiar.app.ui.sessions.CopiedText
import com.vibeskoding.familiar.app.ui.sessions.DeleteDialog
import com.vibeskoding.familiar.app.ui.sessions.DismissDialog
import com.vibeskoding.familiar.app.ui.sessions.OutputSheet
import com.vibeskoding.familiar.app.ui.sessions.ProjectScreen
import com.vibeskoding.familiar.app.ui.sessions.ProjectTool
import com.vibeskoding.familiar.app.ui.sessions.RemovalBar
import com.vibeskoding.familiar.app.ui.sessions.SessionListActions
import com.vibeskoding.familiar.app.ui.sessions.SessionListScreen
import com.vibeskoding.familiar.app.ui.sessions.TrashSheet
import com.vibeskoding.familiar.app.ui.sessions.problemText
import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.ui.system.component.LocalMessages
import com.vibeskoding.familiar.ui.system.component.NoticeAction
import kotlinx.coroutines.flow.flowOn

/** Before the first state: one computer is assumed, so the screen says that it loads and not that it is empty. */
private val LOADING = SessionListUi(sections = null, notices = emptyList(), computerCount = 1, nowMillis = 0)

/**
 * The session list, or the page of one [project], and the folder picker in its place while the person looks for a new
 * folder for a session.
 */
@Composable
internal fun SessionListPlace(
    parts: SessionsParts,
    navigator: Navigator,
    project: ProjectRef?,
    modifier: Modifier = Modifier,
) {
    val state = remember(parts, project) {
        (project?.let(parts.list::stateOf) ?: parts.list.state).flowOn(parts.compute)
    }
    val ui by state.collectAsStateWithLifecycle(LOADING)
    val removals by parts.list.removals.collectAsStateWithLifecycle(initialValue = null)
    var moving by remember { mutableStateOf<SessionEntry?>(null) }
    val actions = remember(parts, navigator) { actionsOf(parts, navigator) { moving = it } }
    OnShortcut(AppShortcut.NewSession, action = actions.onNewSession)
    TellNews(parts.organiser, navigator)
    QuestionOverlays(parts.organiser, ui.controls.computers)
    OutputOverlay(parts.organiser, actions)
    val session = moving
    if (session == null) {
        Column(modifier) {
            if (project == null) {
                SessionListScreen(ui, CliAdapterCopy.commandName, actions, Modifier.weight(1f))
            } else {
                ProjectScreen(ProjectUi(project, ui), actions, navigator::back, Modifier.weight(1f))
            }
            removals?.let { RemovalBar(it, actions.onEvent) }
        }
    } else {
        FolderPlace(
            parts = parts.projects,
            start = ProjectRef(session.ref.computerId, session.row.cwd.orEmpty()),
            label = session.computerLabel,
            onUse = {
                moving = null
                parts.organiser.handle(ListEvent.Move(session, it.folder))
            },
            onBack = { moving = null },
        )
    }
}

private fun actionsOf(parts: SessionsParts, navigator: Navigator, onMove: (SessionEntry) -> Unit) = SessionListActions(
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
    onMove = onMove,
    onTool = { tool, session ->
        navigator.open(
            when (tool) {
                ProjectTool.Files -> Destination.Files(session)
                ProjectTool.Changes -> Destination.Changes(session)
            },
        )
    },
    onProject = { navigator.open(Destination.Project(it.computerId, it.folder)) },
    onTerminal = { navigator.open(Destination.Terminal(it)) },
    onNewSessionIn = {
        parts.organiser.handle(ListEvent.ChooseProject(it))
        navigator.open(Destination.NewSession)
    },
    onEvent = parts.organiser::handle,
)

/** The questions before a delete or a dismiss and the page of the deleted sessions, above the list. */
@Composable
private fun QuestionOverlays(organiser: SessionOrganiser, computers: Map<Long, String>) {
    val question by organiser.question.collectAsStateWithLifecycle()
    val dismissal by organiser.dismissQuestion.collectAsStateWithLifecycle()
    val page by organiser.trashPage.collectAsStateWithLifecycle()
    page?.let { TrashSheet(it, computers, organiser::handle) }
    question?.let { DeleteDialog(it, organiser::handle) }
    dismissal?.let { DismissDialog(it, organiser::handle) }
}

@Composable
private fun OutputOverlay(organiser: SessionOrganiser, actions: SessionListActions) {
    val page by organiser.outputPage.collectAsStateWithLifecycle()
    page?.let { OutputSheet(it, actions) }
}

/** Says what came of what the person asked for. A session that asks something opens as a chat, never as a terminal. */
@Composable
private fun TellNews(organiser: SessionOrganiser, navigator: Navigator) {
    val messages = LocalMessages.current
    val resources by rememberUpdatedState(LocalResources.current)
    val currentNavigator by rememberUpdatedState(navigator)
    LaunchedEffect(organiser, messages) {
        organiser.news.collect { news ->
            messages.show(textOf(news, resources), undoOf(news, resources, organiser::handle))
            if (news is ListNews.AsksFirst) currentNavigator.open(Destination.Chat(news.session))
        }
    }
}

private fun undoOf(news: ListNews, resources: Resources, onEvent: (ListEvent) -> Unit): NoticeAction? {
    val undo = when (news) {
        is ListNews.Archived -> ListEvent.Unarchive(news.sessions)

        is ListNews.GroupDeleted -> ListEvent.RestoreGroup(news.group, news.members)

        is ListNews.AsksFirst, is ListNews.Failed, is ListNews.Moved, is ListNews.Renamed, is ListNews.Stopped,
        is ListNews.Deleted, is ListNews.Restored, ListNews.Restarted, ListNews.Dismissed,
        -> null
    }
    return undo?.let { NoticeAction(resources.getString(R.string.sessions_news_undo)) { onEvent(it) } }
}

private fun textOf(news: ListNews, resources: Resources): String = when (news) {
    is ListNews.Archived -> resources.countText(R.plurals.sessions_news_archived, news.sessions.size)
    is ListNews.GroupDeleted -> resources.countText(R.plurals.sessions_news_group_deleted, news.members.size)
    is ListNews.Renamed -> renamedText(news.hidden, resources)
    is ListNews.Stopped -> stoppedText(news, resources)
    is ListNews.Moved -> resources.getString(R.string.sessions_news_moved, nameOf(news.folder))
    is ListNews.AsksFirst -> resources.getString(R.string.sessions_news_asks_first)
    is ListNews.Failed -> problemText(news.problem, resources)
    is ListNews.Deleted -> deletedText(news, resources)
    is ListNews.Restored -> resources.getString(R.string.sessions_trash_restored, news.title)
    ListNews.Restarted -> resources.getString(R.string.sessions_news_restarted)
    ListNews.Dismissed -> resources.getString(R.string.sessions_news_dismissed)
}

private fun Resources.countText(id: Int, count: Int): String = getQuantityString(id, count, count)

private fun renamedText(hidden: Int, resources: Resources): String = listOfNotNull(
    resources.getString(R.string.sessions_news_renamed),
    hidden.takeIf { it > 0 }?.let { resources.countText(R.plurals.sessions_news_hidden, it) },
).joinToString(" · ")

/** One session says where to find it again; several are counted, and the ones left out are named. */
private fun deletedText(news: ListNews.Deleted, resources: Resources): String {
    if (news == ListNews.Deleted(deleted = 1, elsewhere = 0, failed = 0)) {
        return resources.getString(R.string.sessions_trash_deleted_one)
    }
    return listOfNotNull(
        resources.countText(R.plurals.sessions_trash_deleted, news.deleted),
        news.elsewhere.takeIf { it > 0 }?.let { resources.countText(R.plurals.sessions_trash_skipped_open, it) },
        news.failed.takeIf { it > 0 }?.let { resources.countText(R.plurals.sessions_trash_not_deleted, it) },
        news.jobsLeft.takeIf { it > 0 }?.let { resources.countText(R.plurals.sessions_trash_jobs_not_moved, it) },
    ).joinToString(" · ")
}

private fun stoppedText(news: ListNews.Stopped, resources: Resources): String = listOfNotNull(
    resources.countText(R.plurals.sessions_news_stopped, news.stopped),
    news.failed.takeIf { it > 0 }?.let { resources.countText(R.plurals.sessions_news_not_stopped, it) },
).joinToString(" · ")
