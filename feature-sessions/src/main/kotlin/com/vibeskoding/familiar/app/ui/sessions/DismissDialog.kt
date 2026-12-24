package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.sessions.DismissQuestion
import com.vibeskoding.familiar.app.presentation.sessions.ListEvent
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts

/** The question before a dismiss that erases scratch files; Cancel has the focus. */
@Composable
internal fun DismissDialog(question: DismissQuestion, onEvent: (ListEvent) -> Unit) {
    ConfirmDialog(
        texts = ConfirmTexts(
            title = stringResource(R.string.sessions_dismiss_ask, titleOf(question.session.row)),
            body = pluralStringResource(R.plurals.sessions_dismiss_scratch, question.files, question.files),
            confirm = stringResource(R.string.sessions_dismiss_erase),
        ),
        onConfirm = { onEvent(ListEvent.ConfirmDismiss) },
        onCancel = { onEvent(ListEvent.DropDismiss) },
    )
}
