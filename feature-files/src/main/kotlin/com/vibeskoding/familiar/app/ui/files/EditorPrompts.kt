package com.vibeskoding.familiar.app.ui.files

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.files.R
import com.vibeskoding.familiar.app.presentation.files.EditorEvent
import com.vibeskoding.familiar.app.presentation.files.EditorNotice
import com.vibeskoding.familiar.app.presentation.files.EditorQuestion
import com.vibeskoding.familiar.app.presentation.files.SaveProblem
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.files.visibleText
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.render.DiffText
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** One choice of a question. */
private class Answer(val label: Int, val event: EditorEvent, val weight: ButtonWeight = ButtonWeight.Quiet)

@Composable
internal fun EditorQuestionView(question: EditorQuestion, onEvent: (EditorEvent) -> Unit) {
    when (question) {
        is EditorQuestion.Restore -> QuestionSheet(
            title = stringResource(R.string.files_edit_restore_title),
            body = stringResource(R.string.files_edit_restore_body, timeText(question.savedAtMillis)),
            answers = listOf(
                Answer(R.string.files_edit_drop, EditorEvent.DropDraft),
                Answer(R.string.files_edit_restore, EditorEvent.RestoreDraft, ButtonWeight.Primary),
            ),
            onEvent = onEvent,
            onDismiss = { onEvent(EditorEvent.RestoreDraft) },
        )

        EditorQuestion.Leave -> QuestionSheet(
            title = stringResource(R.string.files_edit_leave_title),
            body = stringResource(R.string.files_edit_leave_body),
            answers = listOf(
                Answer(R.string.files_edit_discard, EditorEvent.Discard, ButtonWeight.Danger),
                Answer(R.string.files_edit_keep, EditorEvent.Dismiss),
                Answer(R.string.files_edit_save, EditorEvent.SaveAndLeave, ButtonWeight.Primary),
            ),
            onEvent = onEvent,
        )

        is EditorQuestion.SaveLinked -> ConfirmDialog(
            texts = ConfirmTexts(
                title = stringResource(R.string.files_edit_linked_title),
                body = stringResource(
                    if (question.outside) R.string.files_edit_outside_body else R.string.files_edit_linked_body,
                    visibleText(question.target),
                ),
                confirm = stringResource(R.string.files_edit_save),
            ),
            onConfirm = { onEvent(EditorEvent.SaveLinked) },
            onCancel = { onEvent(EditorEvent.Dismiss) },
        )

        is EditorQuestion.Conflict -> ConflictSheet(question, onEvent)
    }
}

@Composable
private fun ConflictSheet(question: EditorQuestion.Conflict, onEvent: (EditorEvent) -> Unit) {
    var compared by rememberSaveable { mutableStateOf(false) }
    QuestionSheet(
        title = stringResource(R.string.files_edit_conflict_title),
        body = stringResource(R.string.files_edit_conflict_body),
        answers = listOf(
            Answer(R.string.files_edit_reload, EditorEvent.Reload, ButtonWeight.Danger),
            Answer(R.string.files_edit_overwrite, EditorEvent.Overwrite, ButtonWeight.Danger),
            Answer(R.string.files_edit_beside, EditorEvent.SaveBeside, ButtonWeight.Primary),
        ),
        onEvent = onEvent,
    ) {
        if (compared) {
            DiffText(question.difference, Modifier.fillMaxWidth())
        } else {
            FamiliarButton(stringResource(R.string.files_edit_differences), { compared = true })
        }
    }
}

/** A question with more than one way on. Closing it is [onDismiss], which never loses a change. */
@Composable
private fun QuestionSheet(
    title: String,
    body: String,
    answers: List<Answer>,
    onEvent: (EditorEvent) -> Unit,
    onDismiss: () -> Unit = { onEvent(EditorEvent.Dismiss) },
    extra: @Composable () -> Unit = {},
) {
    val gap = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp())
    ContentSheet(title, onDismiss) {
        Column(Modifier.fillMaxWidth().padding(SpacingTokens.s4.toComposeDp()), gap) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), gap) {
                FamiliarText(body)
                extra()
            }
            FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
                answers.forEach { answer ->
                    FamiliarButton(stringResource(answer.label), { onEvent(answer.event) }, weight = answer.weight)
                }
            }
        }
    }
}

/** What happened to the last save, said aloud too. */
@Composable
internal fun NoticeLine(notice: EditorNotice, onEvent: (EditorEvent) -> Unit) {
    StatusLine(noticeText(notice), LiveMessage) {
        if (notice is EditorNotice.NotSaved || notice is EditorNotice.NoCharacter) {
            FamiliarButton(stringResource(R.string.files_edit_beside), { onEvent(EditorEvent.SaveBeside) })
        }
        if (notice != EditorNotice.Unknown) {
            FamiliarButton(stringResource(R.string.files_close), { onEvent(EditorEvent.Dismiss) })
        }
    }
}

@Composable
private fun noticeText(notice: EditorNotice): String = when (notice) {
    EditorNotice.Saved -> stringResource(R.string.files_edit_saved)
    is EditorNotice.SavedBeside -> stringResource(R.string.files_edit_saved_beside, visibleText(notice.name))
    is EditorNotice.OtherVersionKept -> stringResource(R.string.files_edit_other_kept, visibleText(notice.name))
    is EditorNotice.NoCharacter -> stringResource(R.string.files_edit_no_character, notice.charset)
    is EditorNotice.NotSaved -> stringResource(problemOf(notice.problem))
    EditorNotice.Unknown -> stringResource(R.string.files_edit_unknown)
}

private fun problemOf(problem: SaveProblem): Int = when (problem) {
    SaveProblem.Gone -> R.string.files_edit_gone
    SaveProblem.NotAllowed -> R.string.files_edit_not_allowed
    SaveProblem.NoSpace -> R.string.files_edit_no_space
    SaveProblem.Cut -> R.string.files_edit_cut
    SaveProblem.Failed -> R.string.files_edit_failed
}
