package com.vibeskoding.familiar.app.terminal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.terminal.TerminalTrust
import com.vibeskoding.familiar.app.presentation.terminal.TrustStep
import com.vibeskoding.familiar.app.ui.terminal.TerminalPlaces
import com.vibeskoding.familiar.core.render.visibleText
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts
import com.vibeskoding.familiar.ui.system.component.LocalMessages

/**
 * Explains the question whether [folder] is trusted before the person answers it in the terminal (SC-13), and leaves
 * the terminal after the answer: to the chat when the session works, back when it ended (US-043).
 */
@Composable
internal fun TrustRoute(step: TrustStep?, trust: TerminalTrust, folder: String, places: TerminalPlaces) {
    if (step == TrustStep.Explain) {
        val name = visibleText(folder).text.ifEmpty { stringResource(R.string.terminal_trust_this_folder) }
        val texts = ConfirmTexts(
            title = stringResource(R.string.terminal_trust_title),
            body = stringResource(R.string.terminal_trust_body, name),
            confirm = stringResource(R.string.terminal_trust_open),
        )
        ConfirmDialog(texts, onConfirm = trust::answer, onCancel = places.onBack, weight = ButtonWeight.Primary)
    }
    val messages = LocalMessages.current
    val accepted = stringResource(R.string.terminal_trust_accepted)
    val declined = stringResource(R.string.terminal_trust_declined)
    LaunchedEffect(step) {
        when (step) {
            TrustStep.Accepted -> {
                trust.finished()
                messages.show(accepted)
                places.onChat?.invoke()
            }

            TrustStep.Declined -> {
                trust.finished()
                messages.show(declined)
                places.onBack()
            }

            TrustStep.Explain, TrustStep.Answer, null -> Unit
        }
    }
}
