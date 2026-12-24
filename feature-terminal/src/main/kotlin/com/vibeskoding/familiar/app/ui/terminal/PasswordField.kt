package com.vibeskoding.familiar.app.ui.terminal

import android.view.View
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.editableText
import androidx.compose.ui.semantics.inputText
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.vibeskoding.familiar.app.presentation.terminal.PasswordPrompt
import com.vibeskoding.familiar.app.terminal.R
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.terminal.withoutControls
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

private const val BULLET = "\u2022"

/** Refuses keys that are no part of a password: a pasted line end, tab, escape or any other control character. */
private val NoControls = InputTransformation {
    val typed = asCharSequence()
    val kept = withoutControls(typed)
    if (kept.length != typed.length) replace(0, length, kept)
}

/**
 * The field for the password that [prompt] asks for (US-042). The text lives only in this composition: it is not part
 * of the saved state, the keyboard learns nothing from it, no autofill service is offered to save it, and the screen
 * cannot be captured while the field is there. The next prompt gets a new and empty field.
 */
@Composable
internal fun PasswordField(prompt: PasswordPrompt, actions: PasswordActions) {
    KeepPrivate()
    key(prompt) { PromptField(prompt, actions) }
}

@Composable
private fun PromptField(prompt: PasswordPrompt, actions: PasswordActions) {
    val password = remember { TextFieldState() }
    val focus = remember { FocusRequester() }
    val submit = {
        val typed = password.text.toString()
        password.clearText()
        actions.onSubmit(prompt, typed)
    }
    LaunchedEffect(focus) { focus.requestFocus() }
    val palette = FamiliarTheme.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface.surfaceVariant.toColor())
            .padding(start = SpacingTokens.s4.toComposeDp()),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()), Alignment.CenterVertically) {
            Box(Modifier.weight(1f).heightIn(min = ControlTokens.hitTouch.toComposeDp()), Alignment.CenterStart) {
                val label = stringResource(R.string.terminal_password)
                if (password.text.isEmpty()) {
                    FamiliarText(label, role = TextRole.Row, colour = palette.surface.foregroundMuted)
                }
                BasicSecureTextField(
                    state = password,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics {
                        contentDescription = label
                        // Compose only marks the field as a password; its text stays readable for every
                        // accessibility service. They get the length, as from a field of the platform.
                        val hidden = AnnotatedString(BULLET.repeat(password.text.length))
                        editableText = hidden
                        inputText = hidden
                    },
                    inputTransformation = NoControls,
                    textStyle = TextRole.Row.style.copy(color = palette.surface.foreground.toColor()),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Send),
                    onKeyboardAction = { submit() },
                    cursorBrush = SolidColor(palette.accent.accent.toColor()),
                )
            }
            FamiliarButton(stringResource(R.string.terminal_password_send), submit, weight = ButtonWeight.Primary)
            IconAction(UiAction.Close, stringResource(R.string.terminal_password_close), { actions.onClose(prompt) })
        }
        FamiliarText(
            text = stringResource(R.string.terminal_password_note),
            modifier = Modifier.padding(bottom = SpacingTokens.rowPad.toComposeDp()),
            role = TextRole.Meta,
            colour = palette.surface.foregroundMuted,
        )
    }
}

/** While this is on the screen, the window is left out of screenshots and the recents list, and of autofill. */
@Composable
private fun KeepPrivate() {
    val window = LocalActivity.current?.window
    val view = LocalView.current
    DisposableEffect(window, view) {
        val secure = WindowManager.LayoutParams.FLAG_SECURE
        val wasSecure = window != null && window.attributes.flags and secure != 0
        val autofill = view.importantForAutofill
        window?.addFlags(secure)
        view.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        onDispose {
            if (!wasSecure) window?.clearFlags(secure)
            view.importantForAutofill = autofill
        }
    }
}
