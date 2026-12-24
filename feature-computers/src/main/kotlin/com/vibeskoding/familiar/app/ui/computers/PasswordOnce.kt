package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.app.presentation.computers.PasswordInstall
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.ErrorLine
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.KeepPrivate
import com.vibeskoding.familiar.ui.system.component.secretSemantics
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * The second way to allow this phone: the password of the person, typed once (US-005). The field is a password field,
 * so the keyboard learns nothing from it, and it is emptied the moment the password is taken. The text of a Compose
 * field cannot be overwritten in memory; the copy that leaves it can, and is.
 */
@Composable
internal fun PasswordOnce(username: String, state: PasswordInstall, install: (CharArray) -> Unit) {
    if (state == PasswordInstall.Off) {
        FamiliarText(stringResource(R.string.computers_password_off))
        return
    }
    KeepPrivate()
    // Not saveable: a password is never written to the state of the screen.
    val field = remember { TextFieldState() }
    val submit: () -> Unit = {
        if (field.text.isNotEmpty() && state != PasswordInstall.Working) {
            val password = CharArray(field.text.length) { field.text[it] }
            field.clearText()
            install(password)
        }
    }
    FamiliarText(stringResource(R.string.computers_password_title), role = TextRole.Section)
    problemOf(state)?.let { ErrorLine(it) }
    PasswordField(field, stringResource(R.string.computers_password_field, username), submit)
    FamiliarText(
        text = stringResource(R.string.computers_password_explained),
        role = TextRole.Meta,
        colour = FamiliarTheme.palette.surface.foregroundMuted,
    )
    val label = if (state == PasswordInstall.Working) {
        R.string.computers_password_working
    } else {
        R.string.computers_password_add
    }
    FamiliarButton(stringResource(label), submit)
}

@Composable
private fun PasswordField(state: TextFieldState, label: String, onSubmit: () -> Unit) {
    val palette = FamiliarTheme.palette
    val shape = RoundedCornerShape(ShapeTokens.box.toComposeDp())
    FamiliarText(label, role = TextRole.Meta, colour = palette.surface.foregroundMuted)
    BasicSecureTextField(
        state = state,
        modifier = Modifier.fillMaxWidth().secretSemantics(state, label),
        textStyle = TextRole.Row.style.copy(color = palette.surface.foreground.toColor()),
        onKeyboardAction = { onSubmit() },
        cursorBrush = SolidColor(palette.accent.accent.toColor()),
        decorator = { field ->
            Box(
                modifier = Modifier
                    .background(palette.surface.surface.toColor(), shape)
                    .border(SpacingTokens.s1.toComposeDp() / 2, palette.surface.border.toColor(), shape)
                    .defaultMinSize(minHeight = ControlTokens.textField.toComposeDp())
                    .padding(horizontal = SpacingTokens.edge.toComposeDp()),
                contentAlignment = Alignment.CenterStart,
            ) { field() }
        },
    )
}

@Composable
private fun problemOf(state: PasswordInstall): String? = when (state) {
    PasswordInstall.Idle, PasswordInstall.Working, PasswordInstall.Off -> null
    is PasswordInstall.Refused -> stringResource(R.string.computers_password_refused, state.attempts)
    PasswordInstall.NotReached -> stringResource(R.string.computers_password_not_reached)
    PasswordInstall.NotWritten -> stringResource(R.string.computers_password_not_written)
}
