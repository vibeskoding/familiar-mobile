package com.vibeskoding.familiar.app.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.feature.AppShortcut
import com.vibeskoding.familiar.app.feature.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.SectionHeader
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * The shortcuts that work now, by group, and the note that none answers a card (US-126.1). [shortcuts] is what
 * `LocalShortcuts` has bound: a shortcut that would do nothing is not promised.
 */
@Composable
fun ShortcutSheet(shortcuts: List<AppShortcut>, onDismiss: () -> Unit) {
    ContentSheet(stringResource(R.string.api_shortcuts), onDismiss) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            shortcuts.groupBy { it.group }.forEach { (group, members) ->
                SectionHeader(stringResource(group.label))
                members.forEach { ShortcutRow(it) }
            }
            FamiliarText(
                text = stringResource(R.string.api_shortcuts_note),
                modifier = Modifier.padding(SpacingTokens.padding.toComposeDp()),
                role = TextRole.Meta,
            )
        }
    }
}

@Composable
private fun ShortcutRow(shortcut: AppShortcut) {
    Row(
        Modifier.fillMaxWidth()
            .padding(SpacingTokens.padding.toComposeDp(), SpacingTokens.s2.toComposeDp())
            .semantics(mergeDescendants = true) { },
    ) {
        FamiliarText(stringResource(shortcut.label), Modifier.weight(1f))
        FamiliarText("Ctrl+${shortcut.keyLabel}", role = TextRole.Code)
    }
}
