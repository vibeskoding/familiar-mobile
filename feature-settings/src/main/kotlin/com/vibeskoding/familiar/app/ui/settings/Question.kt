package com.vibeskoding.familiar.app.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.settings.SwitchItem
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts

/** A change that the person confirms first. */
internal sealed interface Question {
    data object TurnOffLock : Question

    data class ClearCache(val computer: Computer?) : Question

    companion object {
        /** Only giving up the app lock is worth a question; turning it on is not. */
        fun needed(item: SwitchItem, on: Boolean): Boolean = item == SwitchItem.AppLock && !on
    }
}

@Composable
internal fun QuestionDialog(question: Question, actions: SettingsActions, onDone: () -> Unit) {
    ConfirmDialog(
        texts = when (question) {
            Question.TurnOffLock -> ConfirmTexts(
                title = stringResource(R.string.settings_unlock_title),
                body = stringResource(R.string.settings_unlock_body),
                confirm = stringResource(R.string.settings_unlock_confirm),
            )

            is Question.ClearCache -> ConfirmTexts(
                title = question.computer?.let { stringResource(R.string.settings_clear_one, it.label) }
                    ?: stringResource(R.string.settings_clear_all),
                body = stringResource(R.string.settings_clear_body),
                confirm = stringResource(R.string.settings_clear_confirm),
            )
        },
        onConfirm = {
            onDone()
            when (question) {
                Question.TurnOffLock -> actions.switch(SwitchItem.AppLock, false)
                is Question.ClearCache -> actions.clear(question.computer)
            }
        },
        onCancel = onDone,
    )
}
