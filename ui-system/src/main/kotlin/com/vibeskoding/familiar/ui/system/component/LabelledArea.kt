package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** An empty field already shows that more than one line fits. */
private const val LINES_AT_LEAST = 3

/** A part of the text of a [ReadingArea] drawn as a chip, from [start] to before [end]; readers hear [spoken]. */
@Immutable
data class AreaChip(val start: Int, val end: Int, val spoken: String)

/** A text field of several lines. It grows with its text and never cuts it. */
@Composable
fun LabelledArea(
    state: TextFieldState,
    texts: FieldTexts,
    modifier: Modifier = Modifier,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
) {
    Area(state, texts, modifier, AreaUse(keyboard, isReadOnly = false, minLines = LINES_AT_LEAST))
}

/**
 * A text to read and to select from, which cannot be changed; [state] tells what is selected. It shows all of its text,
 * and draws each of [chips], which are in order and do not overlap. A screen reader hears the whole text with the
 * spoken words in place of the chips.
 */
@Composable
fun ReadingArea(state: TextFieldState, texts: FieldTexts, chips: List<AreaChip>, modifier: Modifier = Modifier) {
    val text = state.text.toString()
    val spoken = remember(text, chips) { spokenText(text, chips) }
    Area(state, texts, modifier, AreaUse(isReadOnly = true, chips = chips, spoken = spoken))
}

/** What differs between a field to type into and one to read. */
private data class AreaUse(
    val keyboard: KeyboardOptions = KeyboardOptions.Default,
    val isReadOnly: Boolean,
    val minLines: Int = 1,
    val chips: List<AreaChip> = emptyList(),
    val spoken: String? = null,
)

@Composable
private fun Area(state: TextFieldState, texts: FieldTexts, modifier: Modifier, use: AreaUse) {
    val palette = FamiliarTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    var layout by remember { mutableStateOf<(() -> TextLayoutResult?)?>(null) }
    val edge = when {
        texts.problem != null -> palette.accent.danger
        focused -> palette.accent.focus
        else -> palette.surface.border
    }
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(SpacingTokens.s1.toComposeDp())) {
        FamiliarText(texts.label, role = TextRole.Meta, colour = palette.surface.foregroundMuted)
        BasicTextField(
            state = state,
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = use.spoken?.let { "${texts.label}: $it" } ?: texts.label
                texts.problem?.let { error(it) }
            },
            readOnly = use.isReadOnly,
            textStyle = TextRole.Row.style.copy(color = palette.surface.foreground.toColor()),
            keyboardOptions = use.keyboard,
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = use.minLines),
            onTextLayout = { result -> layout = result },
            interactionSource = interaction,
            cursorBrush = SolidColor(palette.accent.accent.toColor()),
            decorator = { field ->
                Box(
                    Modifier
                        .background(palette.surface.surface.toColor(), boxShape)
                        .border(edgeWidth(focused), edge.toColor(), boxShape)
                        .heightIn(min = ControlTokens.hitTouch.toComposeDp())
                        .padding(SpacingTokens.s3.toComposeDp()),
                ) {
                    if (state.text.isEmpty()) {
                        FamiliarText(texts.hint, role = TextRole.Row, colour = palette.surface.foregroundMuted)
                    }
                    Box(Modifier.chips(use.chips) { layout?.invoke() }) { field() }
                }
            },
        )
        texts.problem?.let { FamiliarText(it, role = TextRole.Meta, colour = palette.accent.danger) }
    }
}

/** Draws a filled, edged shape behind each chip. O(number of chips). */
@Composable
private fun Modifier.chips(chips: List<AreaChip>, layout: () -> TextLayoutResult?): Modifier {
    if (chips.isEmpty()) return this
    val fill = FamiliarTheme.palette.code.background.toColor()
    val edge = FamiliarTheme.palette.code.border.toColor()
    return drawBehind {
        val laidOut = layout() ?: return@drawBehind
        val length = laidOut.layoutInput.text.length
        // The layout may still be that of the text before, so a chip beyond its end waits for the next one.
        chips.filter { it.start < it.end && it.end <= length }.forEach { chip ->
            val shape = laidOut.getPathForRange(chip.start, chip.end)
            drawPath(shape, fill)
            drawPath(shape, edge, style = Stroke(Dp.Hairline.toPx()))
        }
    }
}

/** [text] with the spoken words of each chip in its place. O(length of the text and the chips). */
private fun spokenText(text: String, chips: List<AreaChip>): String = buildString(text.length) {
    var read = 0
    chips.forEach { chip ->
        if (chip.start >= read && chip.end <= text.length) {
            append(text, read, chip.start).append(chip.spoken)
            read = chip.end
        }
    }
    append(text, read, text.length)
}
