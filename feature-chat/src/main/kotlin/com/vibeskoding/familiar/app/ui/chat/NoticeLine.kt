package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.Expansion
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.render.textPieces
import com.vibeskoding.familiar.core.render.visibleText
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.NoticeAction
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * A notice or an error as one line. When [text] does not fit, a chevron opens the whole of it, which can be selected;
 * a line that fits has none (US-157.4). [action] stays in view either way.
 */
@Composable
internal fun NoticeLine(text: String, tone: NoticeTone, modifier: Modifier = Modifier, action: NoticeAction? = null) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    var isCut by remember(text) { mutableStateOf(false) }
    val firstLine = remember(text) { visibleText(text.trim().substringBefore('\n')).text }
    val hasMore = isCut || text.trim().contains('\n')
    val expansion = expansionOf(hasMore, isOpen)
    val toggle = Modifier.openable(key = "", expansion) { isOpen = !isOpen }
    Row(
        modifier.fillMaxWidth().heightIn(ControlTokens.hitTouch.toComposeDp()),
        Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
        Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).then(toggle),
            Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
            Alignment.CenterVertically,
        ) {
            Mark(tone)
            if (expansion == Expansion.Open) {
                WholeText(text.trim(), Modifier.weight(1f))
            } else {
                FittingText(firstLine, Modifier.weight(1f)) { isCut = it }
            }
            ExpansionMark(expansion)
        }
        action?.let { FamiliarButton(it.label, it.onClick) }
    }
}

/** All of [text] in pieces, which can be selected with a long press; a tap still closes it. */
@Composable
private fun WholeText(text: String, modifier: Modifier) = SelectionContainer(modifier) {
    val pieces = remember(text) { textPieces(text).map { visibleText(it).text } }
    Column { pieces.forEach { FamiliarText(it, role = TextRole.Meta) } }
}

@Composable
private fun Mark(tone: NoticeTone) = when (tone) {
    NoticeTone.Info -> FamiliarIconImage(
        icon = FamiliarIcon.Info,
        label = null,
        colour = FamiliarTheme.palette.surface.foregroundMuted,
    )

    NoticeTone.Error -> FamiliarIconImage(
        icon = FamiliarIcon.Error,
        label = stringResource(R.string.chat_error_mark),
        colour = FamiliarTheme.palette.accent.danger,
    )
}

/**
 * [text] on one line; [onCut] says whether some of it did not fit, again whenever the width or the size of the text
 * changes.
 */
@Composable
private fun FittingText(text: String, modifier: Modifier, onCut: (Boolean) -> Unit) = Layout(
    content = {
        FamiliarText(text, role = TextRole.Meta, colour = FamiliarTheme.palette.surface.foregroundMuted, maxLines = 1)
    },
    modifier = modifier,
) { measurables, limits ->
    val line = measurables.single()
    onCut(line.maxIntrinsicWidth(limits.maxHeight) > limits.maxWidth)
    val placed = line.measure(limits)
    layout(placed.width, placed.height) { placed.place(0, 0) }
}

private fun expansionOf(hasMore: Boolean, isOpen: Boolean): Expansion = when {
    !hasMore -> Expansion.Nothing
    isOpen -> Expansion.Open
    else -> Expansion.Closed
}
