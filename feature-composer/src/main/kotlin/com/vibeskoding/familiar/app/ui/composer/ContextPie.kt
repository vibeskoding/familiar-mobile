package com.vibeskoding.familiar.app.ui.composer

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.composer.R
import com.vibeskoding.familiar.core.compose.CompactPlan
import com.vibeskoding.familiar.core.compose.CompactWindow
import com.vibeskoding.familiar.core.compose.ContextLevel
import com.vibeskoding.familiar.core.compose.ContextShare
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.IconTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.session.ContextUse
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import java.text.NumberFormat

private const val WEDGE_ALPHA = 0.4f
private const val TOP_DEGREES = -90f
private const val TRACK_ALPHA = 0.3f
private const val RUNNING_DEGREES = 270f
private const val DEGREES_PER_PERCENT = 3.6f
private const val PERCENT = 100

/** The plans in which a tap asks for something; in the others it already waits or cannot reach the computer. */
private val ASKABLE = setOf(CompactPlan.Now, CompactPlan.AfterTurn, CompactPlan.AfterQueue, CompactPlan.Reading)

/** What the context sheet can ask of the session. */
internal data class ContextActions(val onCompact: () -> Unit, val onWindow: (CompactWindow) -> Unit)

/** Where compacting stands for the session on the computer the person named [computer]. */
internal data class CompactNow(val plan: CompactPlan, val computer: String)

/** The context share in the footer; a tap shows the numbers and offers to compact (US-145, US-197). */
@Composable
internal fun ContextButton(
    use: ContextUse,
    now: CompactNow,
    sheet: SheetState,
    actions: ContextActions,
    modifier: Modifier = Modifier,
) {
    val share = ContextShare.of(use) ?: return
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val name = listOfNotNull(usedText(share), levelText(share.level)?.let { stringResource(it) }).joinToString(". ")
    val focus = FamiliarTheme.palette.accent.focus.toColor()
    Box(
        modifier = modifier
            .size(ControlTokens.composerFooter.toComposeDp())
            .border(SpacingTokens.s1.toComposeDp() / 2, if (focused) focus else Color.Transparent)
            .clickable(interaction, indication = null, role = Role.Button) { sheet.isOpen = true }
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        ContextPie(share, isCompacting = now.plan == CompactPlan.Running)
    }
    if (sheet.isOpen) ContextSheet(use, share, now, actions) { sheet.isOpen = false }
}

/**
 * A ring with a wedge clockwise from twelve o'clock, in one colour at every level. While a compaction runs the ring is
 * the running mark: a bright three quarters over a dim track (DEC of parity G-26).
 */
@Composable
private fun ContextPie(share: ContextShare, isCompacting: Boolean) {
    val colour = FamiliarTheme.palette.state.idle.toColor()
    val ring = SpacingTokens.s1.toComposeDp() / 2
    Box(
        Modifier.size(IconTokens.row.toComposeDp()).drawBehind {
            val width = ring.toPx()
            val inset = Offset(width / 2, width / 2)
            val inside = Size(size.width - width, size.height - width)
            drawArc(
                color = colour.copy(alpha = WEDGE_ALPHA),
                startAngle = TOP_DEGREES,
                sweepAngle = share.drawnPercent * DEGREES_PER_PERCENT,
                useCenter = true,
                topLeft = inset,
                size = inside,
            )
            if (isCompacting) {
                drawCircle(colour.copy(alpha = TRACK_ALPHA), radius = inside.minDimension / 2, style = Stroke(width))
                drawArc(colour, TOP_DEGREES, RUNNING_DEGREES, useCenter = false, inset, inside, style = Stroke(width))
            } else {
                drawCircle(colour, radius = inside.minDimension / 2, style = Stroke(width))
            }
        },
    )
}

@Composable
private fun ContextSheet(
    use: ContextUse,
    share: ContextShare,
    now: CompactNow,
    actions: ContextActions,
    onClose: () -> Unit,
) {
    val plan = now.plan
    val locale = LocalConfiguration.current.locales[0]
    val numbers = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    ScrollingSheet(stringResource(R.string.composer_context_title), onClose) {
        FamiliarText(usedText(share), role = TextRole.Row)
        ShareBar(share)
        val figures = R.string.composer_context_figures
        Detail(stringResource(figures, numbers.format(use.usedTokens), numbers.format(use.limitTokens)))
        use.compactAtTokens?.let {
            Detail(stringResource(R.string.composer_context_compacts_at, numbers.format(it)))
        }
        levelText(share.level)?.let { FamiliarText(stringResource(it)) }
        FamiliarButton(
            label = stringResource(R.string.composer_compact_now),
            onClick = {
                onClose()
                actions.onCompact()
            },
            modifier = Modifier.align(Alignment.End),
            enabled = plan in ASKABLE,
        )
        Detail(stringResource(planText(plan), now.computer))
        CompactWindowSection(canChoose = plan != CompactPlan.Unreachable && plan != CompactPlan.Reading) {
            onClose()
            actions.onWindow(it)
        }
    }
}

@Composable
internal fun Detail(text: String) =
    FamiliarText(text, role = TextRole.Meta, colour = FamiliarTheme.palette.surface.foregroundMuted)

/** The same share as a thin bar; the line above it says the number. */
@Composable
private fun ShareBar(share: ContextShare) {
    val palette = FamiliarTheme.palette
    val height = SpacingTokens.s1.toComposeDp()
    Box(Modifier.fillMaxWidth().height(height).clip(CircleShape).background(palette.surface.border.toColor())) {
        val filled = share.percent.toFloat() / PERCENT
        Box(Modifier.fillMaxWidth(filled).fillMaxHeight().background(palette.state.idle.toColor()))
    }
}

@Composable
private fun usedText(share: ContextShare): String {
    val locale = LocalConfiguration.current.locales[0]
    val percent = remember(locale, share) {
        NumberFormat.getPercentInstance(locale).format(share.percent / PERCENT.toDouble())
    }
    return stringResource(R.string.composer_context_used, percent)
}

@StringRes
private fun levelText(level: ContextLevel): Int? = when (level) {
    ContextLevel.Normal -> null
    ContextLevel.Filling -> R.string.composer_context_filling
    ContextLevel.AlmostFull -> R.string.composer_context_almost_full
}

@StringRes
private fun planText(plan: CompactPlan): Int = when (plan) {
    CompactPlan.Now -> R.string.composer_compact_ready
    CompactPlan.AfterTurn -> R.string.composer_compact_after_turn
    CompactPlan.AfterQueue -> R.string.composer_compact_after_queue
    CompactPlan.Waiting -> R.string.composer_compact_waiting
    CompactPlan.Running -> R.string.composer_compacting
    CompactPlan.Reading -> R.string.composer_compact_reading
    CompactPlan.Unreachable -> R.string.composer_compact_unreachable
}
