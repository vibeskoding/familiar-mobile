package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.approvals.R
import com.vibeskoding.familiar.app.presentation.approvals.InputPiece
import com.vibeskoding.familiar.app.presentation.approvals.PieceKind
import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first

/** Lines of the input that show before "Show more", and after it. Both scroll to the end. */
private const val FEW_ROWS = 4
private const val MANY_ROWS = 12

/**
 * The complete input in a box that scrolls. [onReadToEnd] is called once, when its last piece was on the screen or was
 * read out: only then may the card allow anything (US-034.2). Until the list has been measured nothing counts as read,
 * and other [pieces] start at their first line again.
 */
@Composable
internal fun InputReader(pieces: List<InputPiece>, onReadToEnd: () -> Unit, modifier: Modifier = Modifier) =
    key(pieces) { Reader(pieces, onReadToEnd, modifier) }

@Composable
private fun Reader(pieces: List<InputPiece>, onReadToEnd: () -> Unit, modifier: Modifier) {
    val list = rememberLazyListState()
    var tall by rememberSaveable { mutableStateOf(false) }
    val rows = if (tall) MANY_ROWS else FEW_ROWS
    val code = FamiliarTheme.palette.code
    val shape = RoundedCornerShape(ShapeTokens.box.toComposeDp())
    val label = stringResource(R.string.approvals_input)
    val whole = stringResource(R.string.approvals_read_all)
    var announced by remember { mutableStateOf(false) }
    ReadToEnd(list, pieces, onReadToEnd)
    HiddenCount(pieces)
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = readingBoxHeight(rows))
            .background(code.background.toColor(), shape)
            .border(SpacingTokens.s1.toComposeDp() / BORDER_SHARE, code.border.toColor(), shape)
            .semantics {
                contentDescription = if (announced) "$label. ${pieces.joinToString("\n") { it.text }}" else label
                customActions = listOf(
                    CustomAccessibilityAction(whole) {
                        // The whole text becomes the description, which the screen reader then says in full.
                        announced = true
                        onReadToEnd()
                        true
                    },
                )
            }
            .padding(SpacingTokens.s2.toComposeDp()),
        state = list,
    ) {
        // The pieces never move or change while a card is open, so the index is a stable key.
        itemsIndexed(pieces, key = { index, _ -> index }) { _, piece -> Piece(piece) }
    }
    if (tall || list.canScrollForward) {
        val text = if (tall) R.string.approvals_show_less else R.string.approvals_show_more
        FamiliarButton(stringResource(text), onClick = { tall = !tall })
    }
}

/** Calls [onEnd] once when the last item of [list] was on the screen. Before [list] is measured nothing counts. */
@Composable
internal fun ReadToEnd(list: LazyListState, content: Any, onEnd: () -> Unit) {
    val reached by rememberUpdatedState(onEnd)
    LaunchedEffect(list, content) {
        snapshotFlow { list.showsTheEnd() }.filter { it }.first()
        reached()
    }
}

/** True when the last item is measured and lies inside the box down to its end. */
private fun LazyListState.showsTheEnd(): Boolean {
    val last = layoutInfo.visibleItemsInfo.lastOrNull()
    return last != null && last.index == layoutInfo.totalItemsCount - 1 &&
        last.offset + last.size <= layoutInfo.viewportEndOffset
}

@Composable
private fun Piece(piece: InputPiece) {
    val palette = FamiliarTheme.palette
    when (piece.kind) {
        PieceKind.FieldName -> Name(stringResource(R.string.approvals_field, piece.text))
        PieceKind.DescriptionName -> Name(stringResource(R.string.approvals_field_description, piece.text))
        PieceKind.BeforeName -> Name(stringResource(R.string.approvals_edit_before))
        PieceKind.AfterName -> Name(stringResource(R.string.approvals_edit_after))
        PieceKind.Text -> Code(piece.text, palette.code.background)
        PieceKind.Removed -> Code(piece.text, palette.code.diffRemove)
        PieceKind.Added -> Code(piece.text, palette.code.diffAdd)
        PieceKind.PlanHeadingLarge -> PlanLines(piece.text, TextRole.Title, Modifier.semantics { heading() })
        PieceKind.PlanHeadingMedium -> PlanLines(piece.text, TextRole.Row, Modifier.semantics { heading() })
        PieceKind.PlanHeadingSmall -> PlanLines(piece.text, TextRole.Row, Modifier.semantics { heading() })
        PieceKind.PlanProse -> PlanLines(piece.text, TextRole.Body)
        PieceKind.PlanTable -> PlanLines(piece.text, TextRole.Code)
        PieceKind.PlanCode -> PlanCode(piece.text, piece.copy)
    }
}

/** How many characters of the input are shown as codes, so that nobody takes them for text of the source. */
@Composable
private fun HiddenCount(pieces: List<InputPiece>) {
    val hidden = remember(pieces) { pieces.sumOf { it.hidden } }
    if (hidden > 0) Muted(pluralStringResource(R.plurals.approvals_hidden, hidden, hidden))
}

@Composable
private fun Name(text: String) {
    FamiliarText(text, role = TextRole.Meta, colour = FamiliarTheme.palette.surface.foregroundMuted)
}

@Composable
private fun Code(text: String, background: Argb) {
    FamiliarText(text, Modifier.fillMaxWidth().background(background.toColor()), TextRole.Code)
}
