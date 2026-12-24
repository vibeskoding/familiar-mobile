package com.vibeskoding.familiar.app.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.presentation.update.InstallHold
import com.vibeskoding.familiar.app.presentation.update.NextStep
import com.vibeskoding.familiar.app.presentation.update.ReleaseNotes
import com.vibeskoding.familiar.app.presentation.update.UpdateNotice
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.format.formatBytes
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The line over the app about its updates, with at most one button and, when it may be put away, a close mark. */
@Composable
fun UpdateNoticeBar(
    notice: UpdateNotice,
    actions: UpdateActions,
    onDismiss: (UpdateNotice) -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirming by remember(notice) { mutableStateOf<NextStep?>(null) }
    var reading by remember(notice) { mutableStateOf<ReleaseNotes?>(null) }
    UpdateSteps(actions) { take ->
        Row(
            modifier = modifier
                .fillMaxWidth()
                .background(FamiliarTheme.palette.surface.surfaceVariant.toColor())
                .padding(start = SpacingTokens.padding.toComposeDp()),
            horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FamiliarText(
                text = textOf(notice),
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            )
            when (notice) {
                is UpdateNotice.KnownProblem -> notice.next?.let { next ->
                    FamiliarButton(stringResource(R.string.settings_update_now), { confirming = next })
                }

                is UpdateNotice.Offer -> FamiliarButton(labelOf(notice.next), { take(notice.next) })

                is UpdateNotice.Updated ->
                    FamiliarButton(stringResource(R.string.settings_update_read), { reading = notice.notes })
            }
            if (notice !is UpdateNotice.KnownProblem || notice.mayDismiss) {
                IconAction(UiAction.Close, stringResource(R.string.settings_update_dismiss), { onDismiss(notice) })
            }
        }
        confirming?.let { next ->
            ConfirmNow(next, onCancel = { confirming = null }) {
                confirming = null
                take(next)
            }
        }
    }
    reading?.let { notes -> NotesDialog(notes, onClose = { reading = null }) { onDismiss(notice) } }
}

@Composable
private fun textOf(notice: UpdateNotice): String = when (notice) {
    is UpdateNotice.KnownProblem -> stringResource(R.string.settings_update_problem)

    is UpdateNotice.Updated -> stringResource(R.string.settings_update_done, notice.notes.versionName)

    is UpdateNotice.Offer -> when (val next = notice.next) {
        is NextStep.Download -> stringResource(R.string.settings_update_available, next.offer.versionName)

        is NextStep.Install -> if (next.hold == InstallHold.NotAllowed) {
            stringResource(R.string.settings_update_not_allowed)
        } else {
            stringResource(R.string.settings_update_ready, next.offer.versionName)
        }
    }
}

/** The way off a bad version does not wait for Wi-Fi, so it says what it costs first (US-077.1). */
@Composable
private fun ConfirmNow(next: NextStep, onCancel: () -> Unit, onConfirm: () -> Unit) = ConfirmDialog(
    texts = ConfirmTexts(
        title = stringResource(R.string.settings_update_now_title, next.offer.versionName),
        body = stringResource(R.string.settings_update_now_body, formatBytes(next.offer.file.sizeBytes)),
        confirm = stringResource(R.string.settings_update_now),
    ),
    onConfirm = onConfirm,
    onCancel = onCancel,
    weight = ButtonWeight.Primary,
)

@Composable
private fun NotesDialog(notes: ReleaseNotes, onClose: () -> Unit, onRead: () -> Unit) = ConfirmDialog(
    texts = ConfirmTexts(
        title = stringResource(R.string.settings_update_notes, notes.versionName),
        body = notes.text,
        confirm = stringResource(R.string.settings_update_read_done),
    ),
    onConfirm = {
        onClose()
        onRead()
    },
    onCancel = onClose,
    weight = ButtonWeight.Primary,
)
