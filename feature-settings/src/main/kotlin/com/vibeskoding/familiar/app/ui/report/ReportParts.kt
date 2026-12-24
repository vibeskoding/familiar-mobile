package com.vibeskoding.familiar.app.ui.report

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.SectionHeader
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The insets of everything on the sheet that is not a row, which brings its own. */
@Composable
internal fun Modifier.inset(): Modifier = fillMaxWidth()
    .padding(SpacingTokens.padding.toComposeDp(), SpacingTokens.s2.toComposeDp())

@Composable
internal fun Paragraph(text: String, modifier: Modifier = Modifier, role: TextRole = TextRole.Body) {
    FamiliarText(text, modifier.inset(), role)
}

/** A secondary remark. */
@Composable
internal fun Remark(text: String, modifier: Modifier = Modifier) {
    FamiliarText(text, modifier.inset(), TextRole.Meta, FamiliarTheme.palette.surface.foregroundMuted)
}

/** Buttons side by side; they wrap when they do not fit. */
@Composable
internal fun Buttons(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val gap = SpacingTokens.s2.toComposeDp()
    FlowRow(modifier.inset(), Arrangement.spacedBy(gap), Arrangement.spacedBy(gap)) { content() }
}

internal fun LazyListScope.header(title: Int) = item(key = title) { SectionHeader(stringResource(title)) }
