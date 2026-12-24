package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The texts of a field: its [label], a [hint] shown while it is empty, and the [problem] with what was typed. */
data class FieldTexts(val label: String, val hint: String = "", val problem: String? = null)

/** A one-line text field with its label above and its problem below. */
@Composable
fun LabelledField(
    state: TextFieldState,
    texts: FieldTexts,
    modifier: Modifier = Modifier,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    onSubmit: () -> Unit = {},
) {
    val palette = FamiliarTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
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
                contentDescription = texts.label
                texts.problem?.let { error(it) }
            },
            textStyle = TextRole.Row.style.copy(color = palette.surface.foreground.toColor()),
            keyboardOptions = keyboard,
            onKeyboardAction = { default -> if (keyboard.imeAction == ImeAction.Done) onSubmit() else default() },
            lineLimits = TextFieldLineLimits.SingleLine,
            interactionSource = interaction,
            cursorBrush = SolidColor(palette.accent.accent.toColor()),
            decorator = { field ->
                Box(
                    modifier = Modifier
                        .background(palette.surface.surface.toColor(), boxShape)
                        .border(if (focused) SpacingTokens.s1.toComposeDp() / 2 else Dp.Hairline, edge.toColor(), boxShape)
                        .defaultMinSize(minHeight = ControlTokens.hitTouch.toComposeDp())
                        .padding(horizontal = SpacingTokens.s3.toComposeDp()),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (state.text.isEmpty()) {
                        FamiliarText(texts.hint, role = TextRole.Row, colour = palette.surface.foregroundMuted)
                    }
                    field()
                }
            },
        )
        texts.problem?.let { FamiliarText(it, role = TextRole.Meta, colour = palette.accent.danger) }
    }
}
