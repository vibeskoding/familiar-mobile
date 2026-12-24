package com.vibeskoding.familiar.ui.system.render

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.render.MarkdownBlock
import com.vibeskoding.familiar.core.render.codeParts
import com.vibeskoding.familiar.core.render.visibleText
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * All of [code] in one box. Its lines wrap and none is left out. A lazy list draws the parts of [codeParts] itself, so
 * that only those on the screen are laid out.
 */
@Composable
internal fun CodeBlockView(code: MarkdownBlock.Code, modifier: Modifier = Modifier) {
    val parts = remember(code) { codeParts(code) }
    Column(modifier) { parts.forEach { CodePartView(it) } }
}

/** One part of a code block; the parts join without a gap. The first has the language and the copy button. */
@Composable
internal fun CodePartView(part: MarkdownBlock.CodePart, modifier: Modifier = Modifier) {
    val language = part.whole.language.takeIf { part.isFirst }
    Box(modifier.fillMaxWidth().boxPart(part)) {
        Column {
            language?.let {
                FamiliarText(
                    text = visibleText(it).text,
                    modifier = Modifier.padding(
                        start = SpacingTokens.padding.toComposeDp(),
                        top = SpacingTokens.s1.toComposeDp(),
                        end = ControlTokens.hitTouch.toComposeDp(),
                    ),
                    role = TextRole.Meta,
                    colour = FamiliarTheme.palette.surface.foregroundMuted,
                    maxLines = 1,
                )
            }
            CodeText(CodeInput(part.text, part.whole.language), Modifier.insetOf(part))
        }
        if (part.isFirst) {
            CopyAction(stringResource(R.string.render_copy_code), Modifier.align(Alignment.TopEnd)) { part.whole.text }
        }
    }
}

/** Room at the ends of the box only. The button stands beside the first line, and a text wraps at one width. */
@Composable
private fun Modifier.insetOf(part: MarkdownBlock.CodePart): Modifier {
    val side = SpacingTokens.padding.toComposeDp()
    val edge = SpacingTokens.s2.toComposeDp()
    val end = if (part.isFirst) ControlTokens.hitTouch.toComposeDp() else side
    return padding(start = side, end = end)
        .then(if (part.isFirst) Modifier.padding(top = edge) else Modifier)
        .then(if (part.isLast) Modifier.padding(bottom = edge) else Modifier)
}

/** The background and the edge of a box of which this is one part: only its own ends are round and closed. */
@Composable
private fun Modifier.boxPart(part: MarkdownBlock.CodePart): Modifier {
    val fill = FamiliarTheme.palette.code.background.toColor()
    val edge = FamiliarTheme.palette.code.border.toColor()
    val corner = ShapeTokens.box.toComposeDp()
    val line = hairline()
    return drawBehind {
        val radius = CornerRadius(corner.toPx())
        // What lies beyond an open end is cut off, and with it the round corners there.
        val top = if (part.isFirst) 0f else -corner.toPx()
        val bottom = size.height + if (part.isLast) 0f else corner.toPx()
        val half = line.toPx() / 2
        clipRect {
            drawRoundRect(fill, Offset(0f, top), Size(size.width, bottom - top), radius)
            drawRoundRect(
                color = edge,
                topLeft = Offset(half, top + half),
                size = Size(size.width - line.toPx(), bottom - top - line.toPx()),
                cornerRadius = radius,
                style = Stroke(line.toPx()),
            )
        }
    }
}
