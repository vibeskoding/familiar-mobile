package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import com.vibeskoding.familiar.app.composer.R
import com.vibeskoding.familiar.app.presentation.composer.MentionState
import com.vibeskoding.familiar.core.compose.MentionEntry
import com.vibeskoding.familiar.core.design.IconTokens
import com.vibeskoding.familiar.core.design.RowTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.FieldTexts
import com.vibeskoding.familiar.ui.system.component.LabelledField
import com.vibeskoding.familiar.ui.system.icons.FileIconAsset
import com.vibeskoding.familiar.ui.system.icons.FileIcons
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** Finds a file or folder of the session to mention (US-031). The keyboard's Done takes the first match. */
@Composable
internal fun MentionPicker(state: MentionState, filter: TextFieldState, actions: MentionActions) {
    val focus = remember { FocusRequester() }
    val gap = SpacingTokens.padding.toComposeDp()
    ContentSheet(stringResource(R.string.composer_mention_title), actions.onDismiss) {
        val rows = Arrangement.spacedBy(SpacingTokens.block.toComposeDp())
        Column(Modifier.fillMaxWidth().padding(horizontal = gap), rows) {
            LabelledField(
                state = filter,
                texts = FieldTexts(stringResource(R.string.composer_mention_filter)),
                modifier = Modifier.focusRequester(focus),
                keyboard = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
                onSubmit = { state.matches.firstOrNull()?.let(actions.onPick) },
            )
            MentionStatus(state, actions.onRetry)
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
            items(state.matches, key = { (if (it.isFolder) "d" else "f") + it.path }) { MentionRow(it, actions.onPick) }
        }
        LaunchedEffect(Unit) { focus.requestFocus() }
    }
}

@Composable
private fun MentionStatus(state: MentionState, onRetry: () -> Unit) {
    val text = when {
        state.failed -> R.string.composer_mention_failed
        state.matches.isNotEmpty() -> null
        state.loading -> R.string.composer_mention_loading
        else -> R.string.composer_mention_none
    }
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        val muted = FamiliarTheme.palette.surface.foregroundMuted
        text?.let { FamiliarText(stringResource(it), role = TextRole.Meta, colour = muted) }
        if (state.failed) FamiliarButton(stringResource(R.string.composer_retry), onRetry)
    }
}

@Composable
private fun MentionRow(entry: MentionEntry, onPick: (MentionEntry) -> Unit) {
    val icon = if (entry.isFolder) FileIconAsset.Folder else FileIcons.forFile(entry.name)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { onPick(entry) }
            .heightIn(min = RowTokens.menuTouch.toComposeDp())
            .padding(horizontal = SpacingTokens.padding.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(icon.resId), contentDescription = null, Modifier.size(IconTokens.row.toComposeDp()))
        FamiliarText(entry.name, maxLines = 1)
        FamiliarText(
            text = entry.folder,
            modifier = Modifier.weight(1f),
            role = TextRole.Meta,
            colour = FamiliarTheme.palette.surface.foregroundMuted,
            maxLines = 1,
        )
    }
}
