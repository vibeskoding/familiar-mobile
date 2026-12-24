package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.sessions.ListEvent
import com.vibeskoding.familiar.app.presentation.sessions.TrashState
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.session.TrashEntry
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.ui.system.component.ActionRow
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.component.SectionHeader
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** An entry the person wants back, and the computer it lies on. */
private data class Chosen(val computerId: Long, val entry: TrashEntry)

/**
 * The deleted sessions of each computer, the newest first (US-149). A tap asks and then puts one back. [names] are the
 * computers' own, told only when there are several.
 */
@Composable
internal fun TrashSheet(page: Map<Long, TrashState>, names: Map<Long, String>, onEvent: (ListEvent) -> Unit) {
    var chosen by remember { mutableStateOf<Chosen?>(null) }
    ContentSheet(stringResource(R.string.sessions_trash_title), onDismiss = { onEvent(ListEvent.CloseTrash) }) {
        LazyColumn(Modifier.fillMaxWidth()) {
            page.forEach { (computerId, state) ->
                if (page.size > 1) {
                    item(key = "head $computerId") { SectionHeader(cleanName(names[computerId])) }
                }
                computerRows(computerId, state) { chosen = Chosen(computerId, it) }
            }
        }
    }
    chosen?.let { pick ->
        RestoreDialog(pick.entry, onCancel = { chosen = null }) {
            chosen = null
            onEvent(ListEvent.Restore(pick.computerId, pick.entry))
        }
    }
}

private fun LazyListScope.computerRows(computerId: Long, state: TrashState, onPick: (TrashEntry) -> Unit) {
    when (state) {
        TrashState.Reading -> note("reading $computerId") { stringResource(R.string.sessions_trash_looking) }

        TrashState.Offline -> note("offline $computerId") { stringResource(R.string.sessions_trash_connect) }

        is TrashState.Unread -> note("unread $computerId") {
            problemText(state.problem, LocalResources.current)
        }

        is TrashState.Listed -> if (state.entries.isEmpty()) {
            note("empty $computerId") { stringResource(R.string.sessions_trash_empty) }
        } else {
            items(state.entries, key = { "$computerId ${it.folder}" }) { EntryRow(it, onPick) }
        }
    }
}

private fun LazyListScope.note(key: String, text: @Composable () -> String) {
    item(key = key) {
        FamiliarText(text(), Modifier.padding(SpacingTokens.padding.toComposeDp()), TextRole.Meta)
    }
}

/** A folder whose manifest cannot be read says so and cannot be picked (US-149.3). */
@Composable
private fun EntryRow(entry: TrashEntry, onPick: (TrashEntry) -> Unit) {
    val manifest = entry.manifest
    if (manifest == null) {
        val text = stringResource(R.string.sessions_trash_damaged)
        FamiliarText("$text · ${entry.folder}", Modifier.padding(SpacingTokens.padding.toComposeDp()), TextRole.Meta)
        return
    }
    val count = manifest.items.size
    val help = listOfNotNull(
        folderOf(manifest.cwd),
        stringResource(R.string.sessions_trash_deleted_at, localTimeOf(manifest.deletedAtMillis)),
        pluralStringResource(R.plurals.sessions_trash_items, count, count),
    ).joinToString(" · ")
    ActionRow(RowTexts(entryTitle(entry), help = help, icon = FamiliarIcon.History), onClick = { onPick(entry) })
}

private fun entryTitle(entry: TrashEntry): String =
    entry.manifest?.let { it.title.ifEmpty { it.sessionId } } ?: entry.folder

@Composable
private fun RestoreDialog(entry: TrashEntry, onCancel: () -> Unit, onRestore: () -> Unit) {
    val items = entry.manifest?.items.orEmpty()
    val lines = items.map { "• ${stringResource(wordOf(it.kind))}: ${it.path}" }
    val body = (listOf(stringResource(R.string.sessions_trash_restore_body)) + lines).joinToString("\n")
    ConfirmDialog(
        texts = ConfirmTexts(
            title = stringResource(R.string.sessions_trash_restore_title, entryTitle(entry)),
            body = body,
            confirm = stringResource(R.string.sessions_trash_restore),
        ),
        onConfirm = onRestore,
        onCancel = onCancel,
        weight = ButtonWeight.Primary,
    )
}
