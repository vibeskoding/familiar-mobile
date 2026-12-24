package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.ChatRow
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.render.visibleText
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** So many characters fill the open strip on a wide screen; the whole message stands in the conversation. */
private const val STRIP_CHARS = 2_000

/**
 * The message of the person that the reply on the screen answers, over the upper edge of the list. It takes no room in
 * the list, and the next message pushes it out. A tap goes to where the message stands.
 */
@Composable
internal fun PinnedMessage(scroll: TurnScroll, lines: StripLines, modifier: Modifier = Modifier) {
    var height by remember { mutableIntStateOf(0) }
    val pinned by remember(scroll) { derivedStateOf { scroll.pinned(height) } }
    val row = pinned?.row ?: return
    val message = scroll.rows.getOrNull(row) as? ChatRow.Message ?: return
    var isOpen by remember(message.key) { mutableStateOf(false) }
    val region = stringResource(R.string.chat_pinned_region)
    Box(modifier.fillMaxWidth().clipToBounds().semantics { contentDescription = region }) {
        Row(
            Modifier.fillMaxWidth().onSizeChanged { height = it.height }
                .graphicsLayer { translationY = -(pinned?.push ?: 0).toFloat() }
                .background(FamiliarTheme.palette.surface.surfaceVariant.toColor())
                .startEdge(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FamiliarText(
                text = visibleText(message.text.take(STRIP_CHARS)).text,
                modifier = Modifier.weight(1f)
                    .combinedClickable(
                        onClickLabel = stringResource(R.string.chat_pinned_go),
                        onLongClickLabel = expandLabel(isOpen),
                        onLongClick = { isOpen = !isOpen },
                        onClick = { scroll.toStart(row) },
                    )
                    .padding(SpacingTokens.padding.toComposeDp(), SpacingTokens.s2.toComposeDp()),
                maxLines = if (isOpen) lines.open else lines.closed,
            )
            val icon = if (isOpen) FamiliarIcon.KeyboardArrowUp else FamiliarIcon.KeyboardArrowDown
            IconAction(icon, expandLabel(isOpen), { isOpen = !isOpen })
        }
    }
}

@Composable
private fun expandLabel(isOpen: Boolean): String =
    stringResource(if (isOpen) R.string.chat_pinned_collapse else R.string.chat_pinned_expand)

/** A line in the accent colour where reading starts. */
@Composable
private fun Modifier.startEdge(): Modifier {
    val colour = FamiliarTheme.palette.accent.accent.toColor()
    val width = SpacingTokens.s1.toComposeDp() / 2
    return drawBehind {
        val left = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - width.toPx()
        drawRect(colour, Offset(left, 0f), Size(width.toPx(), size.height))
    }
}

/** A button over the messages needs a ground of its own. */
@Composable
private fun Floating(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(ShapeTokens.box.toComposeDp())
    Box(
        Modifier.background(FamiliarTheme.palette.surface.surface.toColor(), shape)
            .border(Dp.Hairline, FamiliarTheme.palette.surface.border.toColor(), shape),
    ) { content() }
}

/** Goes one turn back, or to the newest message with the count of those that came meanwhile. */
@Composable
internal fun TurnButtons(scroll: TurnScroll, hasOlder: Boolean, unread: Int, modifier: Modifier = Modifier) {
    val hasPrevious by remember(scroll) { derivedStateOf { scroll.pinned(stripHeight = 0) != null } }
    val isFar by remember(scroll) { derivedStateOf { scroll.isFar } }
    val isAway by remember(scroll) { derivedStateOf { scroll.list.canScrollBackward } }
    Row(modifier, Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()), Alignment.CenterVertically) {
        if (hasPrevious || (hasOlder && isAway)) {
            Floating {
                val label = stringResource(R.string.chat_previous_turn)
                IconAction(FamiliarIcon.KeyboardArrowUp, label, scroll::toPrevious)
            }
        }
        if (isAway && unread > 0) {
            val label = pluralStringResource(R.plurals.chat_jump_unread, unread, unread)
            FamiliarButton(label, scroll::toLatest, weight = ButtonWeight.Primary)
        }
        if (isFar && unread == 0) {
            Floating {
                IconAction(FamiliarIcon.KeyboardArrowDown, stringResource(R.string.chat_jump), scroll::toLatest)
            }
        }
    }
}
