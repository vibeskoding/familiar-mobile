package com.vibeskoding.familiar.ui.system.component

import android.view.View
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.editableText
import androidx.compose.ui.semantics.inputText
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString

private const val BULLET = "\u2022"

/**
 * While this is on the screen, the window is left out of screenshots, recordings and the recents list, and no autofill
 * service is offered what is typed. Every screen with a field for a secret holds it (US-072.1).
 */
@Composable
fun KeepPrivate() {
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

/**
 * The semantics of a secure text field called [label]. Compose only marks such a field as a password; its text stays
 * readable for every accessibility service. They get its length, as from a field of the platform.
 */
fun Modifier.secretSemantics(state: TextFieldState, label: String): Modifier = semantics {
    contentDescription = label
    val hidden = AnnotatedString(BULLET.repeat(state.text.length))
    editableText = hidden
    inputText = hidden
}
