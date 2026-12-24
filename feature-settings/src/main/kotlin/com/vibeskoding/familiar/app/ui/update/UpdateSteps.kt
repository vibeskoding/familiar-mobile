package com.vibeskoding.familiar.app.ui.update

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.vibeskoding.familiar.app.presentation.update.InstallHold
import com.vibeskoding.familiar.app.presentation.update.NextStep
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts

/**
 * Gives [content] the function that takes a [NextStep]. When Android does not allow installs yet, the step first
 * explains the page it opens (US-074.1), and the answer is read again when the person comes back.
 */
@Composable
internal fun UpdateSteps(actions: UpdateActions, content: @Composable (take: (NextStep) -> Unit) -> Unit) {
    var isExplaining by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(actions) {
        actions.recheckPermission()
        onPauseOrDispose { }
    }
    content { next ->
        when (next) {
            is NextStep.Download -> actions.download()
            is NextStep.Install -> if (next.hold == InstallHold.NotAllowed) isExplaining = true else actions.install()
        }
    }
    if (isExplaining) {
        ConfirmDialog(
            texts = ConfirmTexts(
                title = stringResource(R.string.settings_allow_title),
                body = stringResource(R.string.settings_allow_body),
                confirm = stringResource(R.string.settings_allow_confirm),
            ),
            onConfirm = {
                isExplaining = false
                actions.openPermissionPage()
            },
            onCancel = { isExplaining = false },
            weight = ButtonWeight.Primary,
        )
    }
}
