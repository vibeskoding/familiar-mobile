package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.R
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** Asks before something happens. The focus starts on Cancel; Esc, Back and a tap outside cancel. */
@Composable
fun ConfirmDialog(
    texts: ConfirmTexts,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    weight: ButtonWeight = ButtonWeight.Danger,
) {
    val cancel = remember { FocusRequester() }
    val gap = SpacingTokens.dialogButtonGap.toComposeDp()
    OverlayPanel(texts.title, onCancel) {
        Column(Modifier.fillMaxWidth().padding(SpacingTokens.edgeWide.toComposeDp()), Arrangement.spacedBy(gap)) {
            FamiliarText(texts.title, Modifier.semantics { heading() }, TextRole.Title)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                FamiliarText(texts.body)
            }
            FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap, Alignment.End)) {
                FamiliarButton(stringResource(R.string.system_cancel), onCancel, Modifier.focusRequester(cancel))
                FamiliarButton(texts.confirm, onConfirm, weight = weight)
            }
        }
        LaunchedEffect(Unit) { cancel.requestFocus() }
    }
}
