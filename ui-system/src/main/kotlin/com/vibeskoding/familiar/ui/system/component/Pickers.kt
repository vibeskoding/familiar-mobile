package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.format.TextFilter
import com.vibeskoding.familiar.ui.system.R
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * Chooses one of [items]: a filter that stays in place and a list that is the only thing that scrolls. [selected] is
 * the key of the current choice. Enter in the filter takes the first match.
 */
@Composable
fun PickerSheet(
    title: String,
    items: List<PickerItem>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    selected: String? = null,
) {
    ContentSheet(title, onDismiss) { PickerContent(items, onPick, selected) }
}

@Composable
private fun ColumnScope.PickerContent(items: List<PickerItem>, onPick: (String) -> Unit, selected: String?) {
    val query = rememberTextFieldState()
    val rows = remember(items) { items.distinctBy { it.key } }
    val found by remember(rows) {
        derivedStateOf {
            val filter = TextFilter(query.text.toString())
            rows.filter { filter.matches(it.label, it.detail) }
        }
    }
    LabelledField(
        state = query,
        texts = FieldTexts(stringResource(R.string.system_filter)),
        modifier = Modifier.padding(horizontal = SpacingTokens.padding.toComposeDp()),
        keyboard = KeyboardOptions(imeAction = ImeAction.Done),
        onSubmit = { found.firstOrNull()?.let { onPick(it.key) } },
    )
    LazyColumn(Modifier.weight(1f, fill = false).padding(vertical = SpacingTokens.s2.toComposeDp())) {
        items(found, key = { it.key }) { item ->
            ActionRow(
                texts = RowTexts(item.label, item.detail, item.icon),
                onClick = { onPick(item.key) },
                selected = item.key == selected,
            ) {
                if (item.key == selected) {
                    val accent = FamiliarTheme.palette.accent.accent
                    FamiliarIconImage(FamiliarIcon.Check, stringResource(R.string.system_selected), colour = accent)
                }
            }
        }
    }
    Box(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        if (found.isEmpty()) {
            FamiliarText(
                text = stringResource(R.string.system_no_match),
                modifier = Modifier.padding(SpacingTokens.padding.toComposeDp()),
                colour = FamiliarTheme.palette.surface.foregroundMuted,
            )
        }
    }
}
