package com.vibeskoding.familiar.app.ui.files

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import com.vibeskoding.familiar.app.files.R
import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.design.DensityDp
import com.vibeskoding.familiar.core.design.Dp
import com.vibeskoding.familiar.core.design.IconTokens
import com.vibeskoding.familiar.core.design.RowTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.design.TypeTokens
import com.vibeskoding.familiar.core.files.FolderNote
import com.vibeskoding.familiar.core.files.GitMark
import com.vibeskoding.familiar.core.files.TreeRow
import com.vibeskoding.familiar.core.files.visibleText
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarMenu
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import com.vibeskoding.familiar.ui.system.theme.toTextUnit

/** One level of the tree is this much further in. */
private val INDENT: Dp = Dp.of(12)
private val CHANGE_DOT: Dp = Dp.of(6)

private fun indentOf(level: Int): DensityDp = SpacingTokens.edge + INDENT * level.toFloat()

/** The colour of a name: its own git state, else the most urgent one inside a folder. */
@Composable
private fun nameColour(row: TreeRow.Node): Argb = (row.mark ?: row.inside)?.let { gitColours.of(it) }
    ?: FamiliarTheme.palette.surface.foreground

/** One file or folder. A long press opens [menu]; Right and Left on a keyboard open and close a folder. */
@Composable
internal fun NodeRow(row: TreeRow.Node, onChoose: () -> Unit, menu: List<MenuEntry>, modifier: Modifier = Modifier) {
    var menuOpen by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val surface = FamiliarTheme.palette.surface
    val spoken = spokenText(row)
    val menuLabel = stringResource(R.string.files_row_menu)
    Box(modifier.background((if (focused) surface.surfaceVariant else surface.background).toColor())) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = RowTokens.explorerTree.toComposeDp())
                .onKeyEvent { event ->
                    val turns = event.key == if (row.expanded) Key.DirectionLeft else Key.DirectionRight
                    val opens = row.isFolder && turns && event.type == KeyEventType.KeyDown
                    if (opens) onChoose()
                    opens
                }
                .combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onLongClickLabel = menuLabel,
                    onLongClick = { menuOpen = true },
                    onClick = onChoose,
                )
                .semantics { contentDescription = spoken }
                .padding(start = indentOf(row.level).toComposeDp(), end = SpacingTokens.padding.toComposeDp()),
            horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s1.toComposeDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Chevron(row)
            NodeIcon(row)
            NodeName(row)
            NodeMark(row)
        }
        if (menuOpen) FamiliarMenu(menu, onDismiss = { menuOpen = false })
    }
}

@Composable
private fun Chevron(row: TreeRow.Node) {
    if (!row.isFolder) return Box(Modifier.size(IconTokens.row.toComposeDp()))
    val icon = if (row.expanded) FamiliarIcon.KeyboardArrowDown else FamiliarIcon.ChevronRight
    FamiliarIconImage(icon, label = null, colour = FamiliarTheme.palette.surface.foregroundMuted)
}

@Composable
private fun RowScope.NodeName(row: TreeRow.Node) {
    val line = if (row.mark == GitMark.Deleted) TextDecoration.LineThrough else TextDecoration.None
    BasicText(
        text = visibleText(row.node.name),
        // The row says it all in one sentence.
        modifier = Modifier.weight(1f).clearAndSetSemantics {},
        style = TextRole.Body.style.copy(color = nameColour(row).toColor(), textDecoration = line),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun NodeMark(row: TreeRow.Node) {
    val colour = nameColour(row)
    val mark = row.mark
    when {
        row.locked -> FamiliarIconImage(FamiliarIcon.Lock, null, colour = FamiliarTheme.palette.surface.foregroundMuted)

        mark != null -> BasicText(
            text = mark.letter,
            modifier = Modifier.clearAndSetSemantics {},
            style = TextStyle(colour.toColor(), TypeTokens.extraSmall.toTextUnit(), FontWeight.SemiBold),
        )

        row.inside != null ->
            Box(Modifier.size(CHANGE_DOT.toComposeDp()).background(colour.toColor(), CircleShape))
    }
}

/** What a folder shows instead of entries, or after the first page of them. */
@Composable
internal fun NoteRow(row: TreeRow.Note, onShowMore: () -> Unit, modifier: Modifier = Modifier) {
    val place = modifier.padding(start = (indentOf(row.level) + IconTokens.row).toComposeDp())
    when (val note = row.note) {
        FolderNote.Loading -> NoteText(stringResource(R.string.files_loading), place)
        FolderNote.Empty -> NoteText(stringResource(R.string.files_empty_folder), place)
        is FolderNote.Problem -> NoteText(problemText(note.problem), place)
        is FolderNote.More -> FamiliarButton(stringResource(R.string.files_show_more, note.count), onShowMore, place)
    }
}

@Composable
private fun NoteText(text: String, modifier: Modifier) {
    Box(modifier.heightIn(min = RowTokens.explorerTree.toComposeDp()), Alignment.CenterStart) {
        FamiliarText(text, role = TextRole.Meta, colour = FamiliarTheme.palette.surface.foregroundMuted)
    }
}
