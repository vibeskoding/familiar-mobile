package com.vibeskoding.familiar.ui.system.render

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.vibeskoding.familiar.core.design.IconTokens
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.render.AlertKind
import com.vibeskoding.familiar.core.render.MarkdownBlock
import com.vibeskoding.familiar.core.render.MarkdownItem
import com.vibeskoding.familiar.core.render.documentCard
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

internal fun hairline(): Dp = ShapeTokens.line.toComposeDp()

/** [blocks], one below the other. */
@Composable
internal fun MarkdownBlocks(blocks: List<MarkdownBlock>, onLink: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, Arrangement.spacedBy(chatGap())) {
        blocks.forEach { MarkdownBlockView(it, onLink) }
    }
}

/** One block of Markdown as native text. [onLink] gets the target of a tapped link as written. */
@Composable
fun MarkdownBlockView(block: MarkdownBlock, onLink: (String) -> Unit, modifier: Modifier = Modifier) {
    when (block) {
        is MarkdownBlock.Paragraph -> RichLineText(block.line, onLink, modifier)

        is MarkdownBlock.Heading ->
            RichLineText(block.line, onLink, modifier.semantics { heading() }, headingStyle(block.level))

        is MarkdownBlock.Code -> CodeOrCard(block, onLink, modifier)

        is MarkdownBlock.CodePart -> CodePartView(block, modifier)

        is MarkdownBlock.Quote -> QuoteView(block, onLink, modifier)

        is MarkdownBlock.Items -> Column(modifier, Arrangement.spacedBy(SpacingTokens.s1.toComposeDp())) {
            block.items.forEach { ItemView(it, onLink) }
        }

        is MarkdownBlock.Table -> TableView(block, onLink, modifier)

        MarkdownBlock.Rule -> Box(
            modifier
                .fillMaxWidth()
                .height(hairline())
                .background(FamiliarTheme.palette.surface.border.toColor()),
        )

        is MarkdownBlock.Source -> BasicText(visible(block.text), modifier, style = codeStyle())
    }
}

@Composable
private fun CodeOrCard(code: MarkdownBlock.Code, onLink: (String) -> Unit, modifier: Modifier) {
    val kind = if (LocalDocumentCards.current) remember(code) { documentCard(code) } else null
    if (kind == null) CodeBlockView(code, modifier) else DocumentCard(code, kind, onLink, modifier)
}

@Composable
private fun headingStyle(level: Int): TextStyle {
    val role = when (level) {
        1 -> TextRole.HeadingLarge
        2 -> TextRole.HeadingMedium
        else -> TextRole.HeadingSmall
    }
    return role.style.copy(color = FamiliarTheme.palette.surface.foreground.toColor())
}

@Composable
private fun QuoteView(quote: MarkdownBlock.Quote, onLink: (String) -> Unit, modifier: Modifier) {
    val colour = FamiliarTheme.palette.surface.border.toColor()
    val edge = SpacingTokens.s1.toComposeDp() / 2
    val line = Modifier.drawBehind {
        val left = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - edge.toPx()
        drawRect(colour, Offset(left, 0f), Size(edge.toPx(), size.height))
    }
    val inside = modifier.then(line).padding(start = SpacingTokens.s3.toComposeDp())
    val alert = quote.alert
    if (alert == null) {
        MarkdownBlocks(quote.blocks, onLink, inside)
    } else {
        // The icon and the word say what kind of note it is, so colour is never the only sign.
        Column(inside, Arrangement.spacedBy(SpacingTokens.s1.toComposeDp())) {
            AlertHead(alert)
            MarkdownBlocks(quote.blocks, onLink)
        }
    }
}

@Composable
private fun AlertHead(alert: AlertKind) {
    val (icon, name) = when (alert) {
        AlertKind.Note -> FamiliarIcon.Info to R.string.render_alert_note
        AlertKind.Tip -> FamiliarIcon.Lightbulb to R.string.render_alert_tip
        AlertKind.Important -> FamiliarIcon.Keep to R.string.render_alert_important
        AlertKind.Warning -> FamiliarIcon.Warning to R.string.render_alert_warning
        AlertKind.Caution -> FamiliarIcon.Error to R.string.render_alert_caution
    }
    Row(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s1.toComposeDp())) {
        FamiliarIconImage(icon = icon, label = null, size = IconTokens.row)
        BasicText(stringResource(name), style = bodyStyle().copy(fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun ItemView(item: MarkdownItem, onLink: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(SpacingTokens.s2.toComposeDp())) {
        val isDone = item.isDone
        if (isDone == null) {
            val muted = FamiliarTheme.palette.surface.foregroundMuted.toColor()
            BasicText(
                item.marker,
                Modifier.widthIn(min = SpacingTokens.s3.toComposeDp()),
                style = bodyStyle().copy(color = muted),
            )
        } else {
            TaskMark(isDone)
        }
        MarkdownBlocks(item.blocks, onLink, Modifier.weight(1f))
    }
}

/** A task is told by its icon and by its words, never by colour alone. */
@Composable
private fun TaskMark(isDone: Boolean) {
    val palette = FamiliarTheme.palette
    FamiliarIconImage(
        icon = if (isDone) FamiliarIcon.Check else FamiliarIcon.Block,
        label = stringResource(if (isDone) R.string.render_task_done else R.string.render_task_open),
        modifier = Modifier.padding(top = SpacingTokens.s1.toComposeDp()),
        colour = if (isDone) palette.accent.success else palette.surface.foregroundMuted,
        size = IconTokens.row,
    )
}
