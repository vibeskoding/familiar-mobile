package com.vibeskoding.familiar.app.ui.sessions

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.sessions.DeleteQuestion
import com.vibeskoding.familiar.app.presentation.sessions.ListEvent
import com.vibeskoding.familiar.app.presentation.sessions.PlannedDelete
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.session.PlannedItem
import com.vibeskoding.familiar.core.session.TrashKind
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import com.vibeskoding.familiar.ui.system.R as SystemR

/** The question before sessions are deleted (US-142.0, .3, .4); Cancel has the focus. */
@Composable
internal fun DeleteDialog(question: DeleteQuestion, onEvent: (ListEvent) -> Unit) {
    val cancel = { onEvent(ListEvent.DropDelete) }
    when (question) {
        DeleteQuestion.Reading -> ReadingSheet(cancel)

        is DeleteQuestion.Ready -> ConfirmDialog(
            texts = deleteTexts(question),
            onConfirm = { onEvent(ListEvent.ConfirmDelete) },
            onCancel = cancel,
        )
    }
}

@Composable
private fun ReadingSheet(onCancel: () -> Unit) {
    ContentSheet(stringResource(R.string.sessions_trash_reading), onCancel) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(SpacingTokens.padding.toComposeDp()),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FamiliarButton(stringResource(SystemR.string.cancel), onCancel)
        }
    }
}

@Composable
private fun deleteTexts(question: DeleteQuestion.Ready): ConfirmTexts {
    val single = question.ready.singleOrNull()?.takeIf { question.elsewhere == 0 && question.unread == 0 }
    val running = question.ready.filter { it.plan.running.isNotEmpty() }
    val title = if (single != null) {
        val id = if (running.isEmpty()) R.string.sessions_trash_ask else R.string.sessions_trash_ask_running
        stringResource(id, titleOf(single.session.row))
    } else {
        val count = question.ready.size
        pluralStringResource(R.plurals.sessions_trash_ask_all, count, count)
    }
    val parts = listOfNotNull(
        stopsText(single, running),
        if (single != null) itemsText(single.plan.items) else itemsText(question.ready.flatMap { it.plan.items }),
        single?.let { stringResource(R.string.sessions_trash_where, it.plan.root) },
        leftText(R.plurals.sessions_trash_open_stays, question.elsewhere),
        leftText(R.plurals.sessions_trash_unread_stays, question.unread),
        leftText(R.plurals.sessions_trash_jobs_stay, question.ready.sumOf { it.plan.jobsLeft.size }),
        stringResource(R.string.sessions_trash_note),
    )
    val confirm = if (running.isEmpty()) {
        R.string.sessions_trash_confirm
    } else {
        R.string.sessions_trash_confirm_running
    }
    return ConfirmTexts(title, parts.joinToString("\n\n"), stringResource(confirm))
}

/** What stopping ends, when a process has to end first; of several they are named. */
@Composable
private fun stopsText(single: PlannedDelete?, running: List<PlannedDelete>): String? = when {
    running.isEmpty() -> null

    single != null -> stringResource(R.string.sessions_trash_running_note)

    else -> {
        val names = running.map { titleOf(it.session.row) }.joinToString()
        pluralStringResource(R.plurals.sessions_trash_stopped_first, running.size, running.size, names)
    }
}

@Composable
private fun leftText(id: Int, count: Int): String? = if (count > 0) pluralStringResource(id, count, count) else null

/** One line for each kind of file, with how many files and how large they are together. */
@Composable
private fun itemsText(items: List<PlannedItem>): String {
    val lines = items.groupBy { it.item.kind }.map { (kind, of) -> lineOf(kind, of) }
    return (listOf(stringResource(R.string.sessions_trash_moves)) + lines).joinToString("\n")
}

@Composable
private fun lineOf(kind: TrashKind, items: List<PlannedItem>): String {
    val files = items.sumOf { it.files }.toInt()
    val size = Formatter.formatShortFileSize(LocalContext.current, items.sumOf { it.bytes })
    val count = pluralStringResource(R.plurals.sessions_trash_files, files, files)
    return "• ${stringResource(wordOf(kind))} · $count · $size"
}

internal fun wordOf(kind: TrashKind): Int = when (kind) {
    TrashKind.Transcript -> R.string.sessions_trash_kind_transcript
    TrashKind.SessionFolder -> R.string.sessions_trash_kind_session
    TrashKind.Job -> R.string.sessions_trash_kind_job
    TrashKind.SessionEnvironment -> R.string.sessions_trash_kind_environment
    TrashKind.FileHistory -> R.string.sessions_trash_kind_history
    TrashKind.Tasks -> R.string.sessions_trash_kind_tasks
}
