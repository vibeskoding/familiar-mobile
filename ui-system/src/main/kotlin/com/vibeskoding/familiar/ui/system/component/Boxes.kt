package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.design.BarTokens
import com.vibeskoding.familiar.core.design.IconTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.rememberTurn
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** A key, a fingerprint or a command: it wraps, is never cut, and can be selected. */
@Composable
fun CodeBlock(text: String, modifier: Modifier = Modifier) {
    val code = FamiliarTheme.palette.code
    SelectionContainer(modifier.fillMaxWidth()) {
        FamiliarText(
            text = text,
            modifier = Modifier
                .fillMaxWidth()
                .background(code.background.toColor(), boxShape)
                .border(Dp.Hairline, code.border.toColor(), boxShape)
                .padding(SpacingTokens.padding.toComposeDp()),
            role = TextRole.Code,
        )
    }
}

/** The one bar above a pane: 48 dp, or taller when the user chose large text. */
@Composable
fun PaneBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = BarTokens.appBar.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s1.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

private const val DISC_SHARE = 0.6f
private const val ARC_SWEEP = 270f
private const val ARC_STROKE_SHARE = 0.16f

/** Whether the process of a session is busy. */
enum class StatusShape { Disc, TurningArc }

/** The status mark of a session: a disc, or an arc that turns while it works. The word beside it says the same. */
@Composable
fun StatusMark(shape: StatusShape, colour: Argb, modifier: Modifier = Modifier) {
    val sized = modifier.size(IconTokens.row.toComposeDp())
    when (shape) {
        StatusShape.Disc -> Box(sized.drawBehind { drawCircle(colour.toColor(), size.minDimension * DISC_SHARE / 2) })
        StatusShape.TurningArc -> TurningArc(colour, sized)
    }
}

@Composable
private fun TurningArc(colour: Argb, modifier: Modifier) {
    val angle by rememberTurn()
    Box(
        modifier.graphicsLayer { rotationZ = angle }.drawBehind {
            val stroke = size.minDimension * ARC_STROKE_SHARE
            drawArc(
                color = colour.toColor(),
                startAngle = 0f,
                sweepAngle = ARC_SWEEP,
                useCenter = false,
                topLeft = Offset(stroke, stroke),
                size = Size(size.width - 2 * stroke, size.height - 2 * stroke),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        },
    )
}
