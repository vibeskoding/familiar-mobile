package com.vibeskoding.familiar.app.ui.composer

import android.view.KeyEvent.FLAG_SOFT_KEYBOARD
import android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import com.vibeskoding.familiar.app.presentation.composer.BoxKind
import com.vibeskoding.familiar.app.presentation.composer.EnterPress
import com.vibeskoding.familiar.app.presentation.composer.sends
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * A text box of many lines that grows to 40 % of the window. Enter on a hardware keyboard calls [onSend] when the
 * setting [enterSends] says so; the on-screen keyboard always makes a new line. The keyboard is asked to learn nothing.
 * [watch] sees what is typed.
 */
@Composable
internal fun MessageField(
    state: TextFieldState,
    texts: MessageFieldTexts,
    enterSends: Boolean,
    onSend: () -> Unit,
    interaction: MutableInteractionSource,
    modifier: Modifier = Modifier,
    watch: InputTransformation? = null,
) {
    val palette = FamiliarTheme.palette
    PrivateTextInput {
        BasicTextField(
            state = state,
            modifier = modifier
                .fillMaxWidth()
                .heightIn(ControlTokens.composerMinHeight.toComposeDp(), fieldMaxHeight())
                .onPreviewKeyEvent { event -> sendOnEnter(event, state, enterSends, onSend) }
                .semantics { contentDescription = texts.label },
            inputTransformation = watch,
            textStyle = fieldStyle(texts.kind).copy(color = palette.surface.foreground.toColor()),
            keyboardOptions = keyboardFor(texts.kind),
            lineLimits = TextFieldLineLimits.MultiLine(),
            interactionSource = interaction,
            cursorBrush = SolidColor(palette.accent.accent.toColor()),
            decorator = { field ->
                Box(Modifier.padding(vertical = SpacingTokens.s3.toComposeDp())) {
                    if (state.text.isEmpty()) {
                        FamiliarText(texts.placeholder, colour = palette.surface.foregroundMuted, maxLines = 1)
                    }
                    field()
                }
            },
        )
    }
}

/** A command is typed in the size of a message, in the letters of code. */
@Composable
private fun fieldStyle(kind: BoxKind): TextStyle = when (kind) {
    BoxKind.Message -> TextRole.Message.style
    BoxKind.Shell -> TextRole.Message.style.copy(fontFamily = TextRole.Code.style.fontFamily)
}

/** A command is typed as it is: no capital at its start and no correction. */
private fun keyboardFor(kind: BoxKind): KeyboardOptions = when (kind) {
    BoxKind.Message -> KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
    BoxKind.Shell -> KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false)
}

@Composable
private fun fieldMaxHeight(): Dp {
    val window = LocalWindowInfo.current.containerSize.height
    // Room for the buttons and for one line above and one below the field, which a low window has to keep free.
    val rest = ControlTokens.composerFooter.toComposeDp() * 2
    return with(LocalDensity.current) { minOf((window * FIELD_SHARE).toDp(), (window * DOCK_SHARE).toDp() - rest) }
        .coerceAtLeast(ControlTokens.composerMinHeight.toComposeDp())
}

/** Takes the key only when it sends, so every other Enter stays a new line. */
private fun sendOnEnter(event: KeyEvent, state: TextFieldState, enterSends: Boolean, onSend: () -> Unit): Boolean {
    val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
    val hardware = event.nativeKeyEvent.flags and FLAG_SOFT_KEYBOARD == 0
    val press = EnterPress(event.isShiftPressed, event.isCtrlPressed || event.isMetaPressed, state.composition != null)
    val sends = enter && hardware && press.sends(enterSends)
    if (sends && event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) onSend()
    return sends
}

/** Tells the keyboard not to learn from what is typed here (SR-34). */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun PrivateTextInput(content: @Composable () -> Unit) {
    InterceptPlatformTextInput(
        interceptor = { request, next ->
            next.startInputMethod(
                PlatformTextInputMethodRequest { info ->
                    request.createInputConnection(info).also {
                        info.imeOptions = info.imeOptions or IME_FLAG_NO_PERSONALIZED_LEARNING
                    }
                },
            )
        },
        content = content,
    )
}

/** The box grows to this share of the window (DEC-91). */
private const val FIELD_SHARE = 0.4f

/** The most of the window that everything below the conversation may take (DEC-158). */
private const val DOCK_SHARE = 0.6f
