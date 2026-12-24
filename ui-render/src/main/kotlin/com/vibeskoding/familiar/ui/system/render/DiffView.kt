package com.vibeskoding.familiar.ui.system.render

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.render.DiffLine
import com.vibeskoding.familiar.core.render.DiffLineKind
import com.vibeskoding.familiar.core.render.DiffStat
import com.vibeskoding.familiar.core.render.diffLines
import com.vibeskoding.familiar.core.render.numberWidth
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The lines of a diff are laid out at once, so a longer one comes in steps of so many lines, when asked. */
private const val LINES_AT_ONCE = 500

/** Stands where unchanged lines were left out and nothing says which. */
private const val GAP = "\u22ef"

/** What happens to a line that is longer than the screen is wide. */
enum class LongLines { Scroll, Wrap }

/**
 * One unified [diff] of one file: every line with its number, its sign and the colour of its change, and the changed
 * words marked. A list that must stay lazy draws the pieces of [diffLines] with [DiffLinesView] itself.
 */
@Composable
fun DiffText(diff: String, modifier: Modifier = Modifier) {
    val lines = remember(diff) { diffLines(diff) }
    val width = remember(lines) { numberWidth(lines) }
    var longLines by rememberSaveable { mutableStateOf(LongLines.Scroll) }
    var count by rememberSaveable { mutableIntStateOf(LINES_AT_ONCE) }
    val shape = RoundedCornerShape(ShapeTokens.box.toComposeDp())
    Column(modifier.fillMaxWidth().clip(shape).border(hairline(), FamiliarTheme.palette.code.border.toColor(), shape)) {
        DiffHead(remember(lines) { statOf(lines) }, longLines, onLongLines = { longLines = it })
        DiffLinesView(remember(lines, count) { lines.take(count) }, width, longLines)
        val left = lines.size - count
        if (left > 0) {
            FamiliarButton(pluralStringResource(R.plurals.render_more_lines, left, left), { count += LINES_AT_ONCE })
        }
    }
}

private fun statOf(lines: List<DiffLine>) =
    DiffStat(lines.count { it.kind == DiffLineKind.Added }, lines.count { it.kind == DiffLineKind.Removed })

/** How much a diff changes, and the way to wrap its long lines or scroll them. */
@Composable
fun DiffHead(stat: DiffStat, longLines: LongLines, onLongLines: (LongLines) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().background(FamiliarTheme.palette.surface.surfaceVariant.toColor())
            .padding(start = SpacingTokens.padding.toComposeDp()),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        DiffStatText(stat)
        val (state, next) = when (longLines) {
            LongLines.Scroll -> R.string.render_wrap_off to LongLines.Wrap
            LongLines.Wrap -> R.string.render_wrap_on to LongLines.Scroll
        }
        val stateText = stringResource(state)
        IconAction(
            icon = FamiliarIcon.WrapText,
            label = stringResource(R.string.render_wrap),
            onClick = { onLongLines(next) },
            modifier = Modifier.semantics { stateDescription = stateText },
        )
    }
}

/** The figures of [stat]: green for added lines and red for removed ones; a zero is left out. */
@Composable
fun DiffStatText(stat: DiffStat, modifier: Modifier = Modifier) {
    val added = pluralStringResource(R.plurals.render_added, stat.added, stat.added)
    val removed = pluralStringResource(R.plurals.render_removed, stat.removed, stat.removed)
    val accent = FamiliarTheme.palette.accent
    Row(modifier, Arrangement.spacedBy(SpacingTokens.s1.toComposeDp())) {
        if (stat.added > 0) {
            val named = Modifier.semantics { contentDescription = added }
            FamiliarText("+${stat.added}", named, TextRole.Meta, accent.success, maxLines = 1)
        }
        if (stat.removed > 0) {
            val named = Modifier.semantics { contentDescription = removed }
            FamiliarText("\u2212${stat.removed}", named, TextRole.Meta, accent.danger, maxLines = 1)
        }
    }
}

/**
 * Some [lines] of a diff whose longest line number has [numberWidth] digits. They are laid out at once: a long diff is
 * given in pieces.
 */
@Composable
fun DiffLinesView(lines: List<DiffLine>, numberWidth: Int, longLines: LongLines, modifier: Modifier = Modifier) {
    val base = modifier.fillMaxWidth().background(FamiliarTheme.palette.code.background.toColor())
    val sized = when (longLines) {
        LongLines.Wrap -> base

        // Every line is as wide as the longest, so the colour of a change has no ragged end.
        LongLines.Scroll -> base.horizontalScroll(rememberScrollState()).width(IntrinsicSize.Max)
    }
    Column(sized) { lines.forEach { LineView(it, numberWidth) } }
}

@Composable
private fun LineView(line: DiffLine, numberWidth: Int) {
    val code = FamiliarTheme.palette.code
    val (background, marked) = when (line.kind) {
        DiffLineKind.Added -> code.diffAdd.toColor() to code.diffAddWord.toColor()
        DiffLineKind.Removed -> code.diffRemove.toColor() to code.diffRemoveWord.toColor()
        DiffLineKind.Context, DiffLineKind.Note -> Color.Transparent to Color.Transparent
    }
    val muted = FamiliarTheme.palette.surface.foregroundMuted.toColor()
    Row(
        Modifier.fillMaxWidth().background(background).padding(horizontal = SpacingTokens.linePad.toComposeDp())
            .semantics(mergeDescendants = true) {},
        Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
    ) {
        if (line.kind == DiffLineKind.Note) {
            BasicText(line.text.text.ifEmpty { GAP }, style = codeStyle().copy(color = muted))
        } else {
            val name = nameOf(line)
            DisableSelection {
                BasicText(
                    text = line.number?.toString().orEmpty().padStart(numberWidth) + " " + signOf(line.kind),
                    modifier = Modifier.semantics { contentDescription = name },
                    style = codeStyle().copy(color = muted),
                    softWrap = false,
                )
            }
            val escape = escapeStyle()
            BasicText(remember(line, marked, escape) { textOf(line, marked, escape) }, style = codeStyle())
        }
    }
}

private fun signOf(kind: DiffLineKind): Char = when (kind) {
    DiffLineKind.Added -> '+'
    DiffLineKind.Removed -> '\u2212'
    DiffLineKind.Context, DiffLineKind.Note -> ' '
}

/** What a screen reader says before the text of [line]. */
@Composable
private fun nameOf(line: DiffLine): String {
    val number = line.number?.let { stringResource(R.string.render_diff_line, it) }
    val change = when (line.kind) {
        DiffLineKind.Added -> stringResource(R.string.render_diff_added)
        DiffLineKind.Removed -> stringResource(R.string.render_diff_removed)
        DiffLineKind.Context, DiffLineKind.Note -> null
    }
    return listOfNotNull(change, number).joinToString()
}

private fun textOf(line: DiffLine, marked: Color, escape: SpanStyle): AnnotatedString {
    val change = line.changed?.let { AnnotatedString.Range(SpanStyle(background = marked), it.start, it.end) }
    return AnnotatedString(line.text.text, line.text.marks.escapes(escape) + listOfNotNull(change))
}
