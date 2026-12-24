package com.vibeskoding.familiar.app.ui.files

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import com.vibeskoding.familiar.app.files.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.document.nextMatch
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FieldTexts
import com.vibeskoding.familiar.ui.system.component.LabelledField
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

private const val TAB = "\t"

/** Characters that code needs often and a phone keyboard hides. */
private val SYMBOLS = listOf("{", "}", "[", "]", "(", ")", "<", ">", "/", "\\", "|", "\"", "'", ":", ";", "=", "_", "-")

/** The row above the keyboard: undo, redo, find, and what the phone keyboard lacks (US-083.5). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EditorKeys(field: TextFieldState) {
    var finding by rememberSaveable { mutableStateOf(false) }
    if (finding) FindRow(field)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(SpacingTokens.s1.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s1.toComposeDp()),
    ) {
        val history = field.undoState
        FamiliarButton(stringResource(R.string.files_edit_undo), history::undo, enabled = history.canUndo)
        FamiliarButton(stringResource(R.string.files_edit_redo), history::redo, enabled = history.canRedo)
        FamiliarButton(stringResource(R.string.files_edit_find), { finding = !finding })
        FamiliarButton(stringResource(R.string.files_edit_tab), { field.type(TAB) })
        SYMBOLS.forEach { symbol -> FamiliarButton(symbol, { field.type(symbol) }) }
    }
}

/** Puts [characters] where the cursor is, in place of what is selected. */
private fun TextFieldState.type(characters: String) = edit {
    val at = selection.min
    replace(at, selection.max, characters)
    selection = TextRange(at + characters.length)
}

@Composable
private fun FindRow(field: TextFieldState) {
    val query = rememberTextFieldState()
    var missing by remember { mutableStateOf<String?>(null) }
    val find = {
        val wanted = query.text.toString()
        val match = nextMatch(field.text.toString(), wanted, field.selection.max)
        missing = wanted.takeIf { match == null && it.isNotEmpty() }
        if (match != null) field.edit { selection = TextRange(match.first, match.last + 1) }
    }
    val none = stringResource(R.string.files_edit_no_match).takeIf { missing == query.text.toString() }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = SpacingTokens.padding.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
        verticalAlignment = Alignment.Bottom,
    ) {
        val texts = FieldTexts(stringResource(R.string.files_edit_find), problem = none)
        LabelledField(query, texts, Modifier.weight(1f), onSubmit = find)
        FamiliarButton(stringResource(R.string.files_edit_next), find)
    }
}
