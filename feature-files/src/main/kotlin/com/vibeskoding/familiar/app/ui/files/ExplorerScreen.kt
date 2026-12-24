package com.vibeskoding.familiar.app.ui.files

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.files.R
import com.vibeskoding.familiar.app.presentation.files.ExplorerEvent
import com.vibeskoding.familiar.app.presentation.files.ExplorerState
import com.vibeskoding.familiar.app.presentation.files.GitLine
import com.vibeskoding.familiar.core.design.RowTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.files.FolderProblem
import com.vibeskoding.familiar.core.files.TreeRow
import com.vibeskoding.familiar.core.files.pinnedAbove
import com.vibeskoding.familiar.core.files.visibleText
import com.vibeskoding.familiar.ui.system.component.AppBar
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** Tag of the scrolling tree, for tests. */
internal const val TREE_TAG = "files-tree"

/** The Explorer: the git line above one tree that shows everything (SC-17, SC-29). */
@Composable
fun ExplorerScreen(
    state: ExplorerState,
    onEvent: (ExplorerEvent) -> Unit,
    actions: ExplorerActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().background(FamiliarTheme.palette.surface.background.toColor())) {
        val project = state.tree?.root?.substringAfterLast('/')?.let(::visibleText)
        AppBar(stringResource(R.string.files_title), subtitle = project, onBack = actions.onBack) {
            IconAction(UiAction.Refresh, stringResource(R.string.files_refresh), { onEvent(ExplorerEvent.Refresh) })
        }
        if (state.tree != null) state.problem?.let { ProblemLine(it) }
        (state.git as? GitLine.Branch)?.let { line ->
            BranchLine(line, onBranch = { onEvent(ExplorerEvent.ShowBranch(line)) }, onChanges = actions.onChanges)
        }
        when {
            state.tree != null -> Tree(state.rows, onEvent, actions, Modifier.weight(1f))
            state.problem != null -> CannotOpen(state.problem) { onEvent(ExplorerEvent.Refresh) }
            else -> Centred { MutedText(stringResource(R.string.files_loading)) }
        }
    }
    state.prompt?.let { ExplorerPromptView(it, onEvent) }
}

@Composable
private fun MutedText(text: String) =
    FamiliarText(text, role = TextRole.Meta, colour = FamiliarTheme.palette.surface.foregroundMuted)

@Composable
internal fun Centred(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(SpacingTokens.s6.toComposeDp()),
        verticalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp(), Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        content()
    }
}

/** The project did not open: nothing else can be shown. */
@Composable
private fun CannotOpen(problem: FolderProblem, onRetry: () -> Unit) {
    Centred {
        FamiliarText(problemText(problem), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        FamiliarButton(stringResource(R.string.files_retry), onRetry)
    }
}

/** What is in view may be old; the tree stays usable. */
@Composable
private fun ProblemLine(problem: FolderProblem) {
    FamiliarText(
        text = stringResource(R.string.files_old_content, problemText(problem)),
        modifier = Modifier
            .fillMaxWidth()
            .background(FamiliarTheme.palette.surface.surfaceVariant.toColor())
            .padding(SpacingTokens.padding.toComposeDp(), SpacingTokens.s1.toComposeDp())
            .semantics { liveRegion = LiveRegionMode.Polite },
        role = TextRole.Meta,
    )
}

@Composable
private fun BranchLine(line: GitLine.Branch, onBranch: () -> Unit, onChanges: () -> Unit) {
    val branch = line.branch
    val dirty = if (line.changes == 0) "" else "*"
    val name = visibleText(branch.name ?: stringResource(R.string.files_branch_detached))
    val place = Modifier
        .heightIn(min = RowTokens.explorerTree.toComposeDp())
        .padding(horizontal = SpacingTokens.padding.toComposeDp(), vertical = SpacingTokens.s1.toComposeDp())
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val label = stringResource(R.string.files_branch_open)
        Row(
            modifier = Modifier.weight(1f).clickable(onClickLabel = label, onClick = onBranch).then(place),
            horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
        ) {
            FamiliarText("\u2387 $name$dirty", Modifier.weight(1f, fill = false), TextRole.Meta, maxLines = 1)
            if (branch.upstream != null) MutedText("\u2191${branch.ahead} \u2193${branch.behind}")
        }
        val changes = line.changes?.let { pluralStringResource(R.plurals.files_changes, it, it) }
            ?: stringResource(R.string.files_many_changes)
        Box(Modifier.clickable(onClick = onChanges).then(place)) { MutedText("$changes \u203A") }
    }
}

/** The one scroller, with the open folders above the first row pinned over it (US-059.4). */
@Composable
private fun Tree(rows: List<TreeRow>, onEvent: (ExplorerEvent) -> Unit, actions: ExplorerActions, modifier: Modifier) {
    val list = rememberLazyListState()
    val pinned by remember(rows) { derivedStateOf { rows.pinnedOver(list.firstVisibleItemIndex) } }
    Box(modifier.fillMaxWidth()) {
        LazyColumn(Modifier.fillMaxSize().testTag(TREE_TAG), state = list) {
            itemsIndexed(rows, key = { _, row -> row.key }) { _, row -> AnyRow(row, onEvent, actions) }
        }
        Column { pinned.forEach { AnyRow(rows[it], onEvent, actions) } }
    }
}

/** The pinned rows cover the first ones, so the folder of the first row that is really in view decides. O(depth). */
private fun List<TreeRow>.pinnedOver(first: Int): List<Int> {
    val above = pinnedAbove(first)
    return pinnedAbove(first + above.size).filter { it < first + above.size }
}

@Composable
private fun AnyRow(row: TreeRow, onEvent: (ExplorerEvent) -> Unit, actions: ExplorerActions) {
    when (row) {
        is TreeRow.Node -> NodeRow(row, { onEvent(ExplorerEvent.Choose(row)) }, nodeMenu(row, onEvent, actions))
        is TreeRow.Note -> NoteRow(row, { onEvent(ExplorerEvent.ShowMore(row.folder)) })
    }
}

@Composable
private fun nodeMenu(row: TreeRow.Node, onEvent: (ExplorerEvent) -> Unit, actions: ExplorerActions): List<MenuEntry> =
    listOf(
        MenuEntry(UiAction.Copy, stringResource(R.string.files_copy_path), { actions.onCopyPath(row.node) }),
        MenuEntry(
            action = UiAction.Mention,
            label = stringResource(R.string.files_mention),
            onClick = { actions.onMention(row.node) },
            enabled = !row.locked,
        ),
        MenuEntry(UiAction.Details, stringResource(R.string.files_details), {
            onEvent(ExplorerEvent.ShowDetails(row.node))
        }),
    )
